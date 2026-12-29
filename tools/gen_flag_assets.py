#!/usr/bin/env python3
"""HyColonies flag/map asset generator (build time, deterministic).

Hytale 0.8.3 cannot tint a block or a world-map marker per colony at runtime with two colours
(block "Tint" is a per-block-type single multiply; the map marker TintComponent is one multiply
too). So every emblem is pre-tinted here for each (pattern, primary, secondary) combination.

Inputs (art delivered by Arteiro, docs/art/flags/):
  masks_32/emblem_<pattern>_32.png, masks_64/emblem_<pattern>_64.png   key-colour masks
  markers_24/marker_<type>_24.png                                      building pins
  banner_v1/ColonyBanner.blockymodel, banner_base_64x128.png, banner_shade_64x128.png, banner_v1/masks_16 (all 16 patterns)

Outputs under src/main/resources:
  Common/UI/WorldMap/MapMarkers/HyColonies_Map_<type>.png
  Common/UI/WorldMap/MapMarkers/HyColonies_Colony_<pattern>.png                 (mask, untinted fallback)
  Common/UI/WorldMap/MapMarkers/HyColonies_Colony_<pattern>_<pri>_<sec>.png     (pre-tinted, 24 px pin)
  Common/UI/Custom/Pages/Flags/Emblem_<pattern>_<pri>_<sec>.png                 (pre-tinted 32 px shield)
  Common/Blocks/HyColonies/Banners/ColonyBanner.blockymodel
  Common/Blocks/HyColonies/Banners/HyColonies_Banner_<pattern>_<pri>_<sec>.png  (pre-tinted 64x128, banner_v1 composition)
  Server/Item/Items/HyColonies/HyColonies_Colony_Banner.json                    (states per combo)
  src/main/resources/Server/HyColonies/flag_palette.json                        (palette copy for tests/docs)

Usage: python3 tools/gen_flag_assets.py [--vanilla-banner PNG] [--vanilla-model FILE] [--check]
"""
import argparse
import io
import json
import math
import os
import re
import sys
import zipfile

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ART = os.path.join(ROOT, "docs", "art", "flags")
RES = os.path.join(ROOT, "src", "main", "resources")

# Single source of truth: ColonyColor.java. Parsed, never duplicated.
def read_palette():
    src = open(os.path.join(ROOT, "src", "main", "java", "com", "hycolonies", "core", "flag", "ColonyColor.java"), encoding="utf-8").read()
    out = []
    for m in re.finditer(r'^\s+([A-Z_]+)\("([^"]+)", 0x([0-9A-Fa-f]{6}), "([^"]+)"\)', src, re.M):
        out.append((m.group(1).lower(), m.group(2), "#" + m.group(3).upper(), m.group(4)))
    if len(out) != 16:
        raise SystemExit("expected 16 colours in ColonyColor.java, found %d" % len(out))
    return out

def read_patterns():
    src = open(os.path.join(ROOT, "src", "main", "java", "com", "hycolonies", "core", "flag", "EmblemPattern.java"), encoding="utf-8").read()
    body = src[src.index("enum EmblemPattern"):]
    ids = [m.group(1).lower() for m in re.finditer(r'^\s+([A-Z_]+)\("', body, re.M)]
    return ids

KEY_PRIMARY = (255, 0, 0, 255)
KEY_SECONDARY = (0, 255, 0, 255)
KEY_PRI_SHADE = (0, 0, 255, 255)
KEY_SEC_SHADE = (0, 255, 255, 255)
OUTLINE = (42, 26, 16, 255)
TRANSPARENT = (0, 0, 0, 0)
SHADE = 0.74

def rgb(hx):
    return tuple(int(hx[i:i + 2], 16) for i in (1, 3, 5))

def darken(c):
    return tuple(max(0, int(v * SHADE)) for v in c[:3])

def tint_mask(mask, pri, sec):
    """Replace key colours exactly as docs/art/flags/README.md section 4."""
    mask = mask.convert("RGBA")
    out = Image.new("RGBA", mask.size, TRANSPARENT)
    s = mask.load(); d = out.load()
    table = {
        KEY_PRIMARY: pri + (255,),
        KEY_SECONDARY: sec + (255,),
        KEY_PRI_SHADE: darken(pri) + (255,),
        KEY_SEC_SHADE: darken(sec) + (255,),
    }
    for y in range(mask.size[1]):
        for x in range(mask.size[0]):
            c = s[x, y]
            if c[3] == 0:
                continue
            d[x, y] = table.get(c, (c[0], c[1], c[2], 255))
    return out

# ---------------------------------------------------------------- missing masks
# Arteiro delivered 12 masks. plain, circle, triangle and crescent are drawn here with the same
# shield geometry and key colours (same algorithm as docs/art/flags/gen_emblems_and_markers.py).
def inside_shield_32(x, y):
    if y < 2 or y > 29:
        return False
    if y <= 16:
        return 4 <= x <= 27
    t = (y - 16) / 13.0
    half = 11.5 * (1.0 - (t ** 1.55))
    return abs(x - 15.5) <= half + 0.35

def shield_masks():
    interior = [[inside_shield_32(x, y) for x in range(32)] for y in range(32)]
    outline = [[False] * 32 for _ in range(32)]
    for y in range(32):
        for x in range(32):
            if interior[y][x]:
                for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                    nx, ny = x + dx, y + dy
                    if nx < 0 or nx >= 32 or ny < 0 or ny >= 32 or not interior[ny][nx]:
                        outline[y][x] = True
                        break
    fill = [[interior[y][x] and not outline[y][x] for x in range(32)] for y in range(32)]
    return fill, outline

FILL, OUTL = shield_masks()

def extra_secondary(pid, x, y):
    if pid == "plain":
        return False
    if pid == "circle":
        return math.hypot(x - 15.5, y - 14.5) <= 6.2
    if pid == "triangle":
        # upward triangle, apex at y=6, base y=22
        if y < 6 or y > 22:
            return False
        half = (y - 6) * (9.0 / 16.0)
        return abs(x - 15.5) <= half + 0.3
    if pid == "crescent":
        outer = math.hypot(x - 15.0, y - 14.5) <= 7.6
        inner = math.hypot(x - 18.2, y - 13.2) <= 6.6
        return outer and not inner
    raise KeyError(pid)

def make_mask_32(pid):
    img = Image.new("RGBA", (32, 32), TRANSPARENT)
    px = img.load()
    for y in range(32):
        for x in range(32):
            if OUTL[y][x]:
                px[x, y] = OUTLINE
            elif FILL[y][x]:
                sec = extra_secondary(pid, x, y)
                shade = (x + 1 < 32 and OUTL[y][x + 1]) or (y + 1 < 32 and OUTL[y + 1][x])
                if sec:
                    px[x, y] = KEY_SEC_SHADE if shade else KEY_SECONDARY
                else:
                    px[x, y] = KEY_PRI_SHADE if shade else KEY_PRIMARY
    return img

EXTRA_PATTERNS = ["plain", "circle", "triangle", "crescent"]

BANNER_V1 = os.path.join(ART, "banner_v1")

def load_masks(patterns):
    """Prefer banner_v1 masks (all 16 patterns). Fall back to masks_32, then to the local drawing."""
    masks = {}
    for p in patterns:
        v1 = os.path.join(BANNER_V1, "masks_16", "emblem_%s_32.png" % p)
        f32 = os.path.join(ART, "masks_32", "emblem_%s_32.png" % p)
        if os.path.exists(v1):
            m32 = Image.open(v1).convert("RGBA")
            masks[p] = (m32, m32, "banner_v1")
        elif os.path.exists(f32):
            m32 = Image.open(f32).convert("RGBA")
            masks[p] = (m32, m32, "arteiro")
        elif p in EXTRA_PATTERNS:
            m32 = make_mask_32(p)
            masks[p] = (m32, m32, "generated")
        else:
            raise SystemExit("no mask for pattern " + p)
    return masks

# ---------------------------------------------------------------- colony marker pin (24 px)
TINTA = OUTLINE
GOLD = (245, 208, 122, 255)
PIN_BG = (24, 32, 44, 255)

def colony_marker_24(mask32, pri, sec):
    """Round 24 px pin (gold ring, dark rim) with the tinted 32 px shield scaled to 16 px."""
    im = Image.new("RGBA", (24, 24), TRANSPARENT)
    px = im.load()
    cx, cy = 11.5, 11.5
    for y in range(24):
        for x in range(24):
            d = math.hypot(x - cx, y - cy)
            if d <= 11.3:
                if d >= 10.1:
                    px[x, y] = TINTA
                elif d >= 8.7:
                    px[x, y] = GOLD
                else:
                    px[x, y] = PIN_BG
    shield = tint_mask(mask32, pri, sec).resize((16, 16), Image.NEAREST)
    # NEAREST downscale of 32->16 keeps every other pixel; good enough for a pin and keeps key colours exact.
    im.alpha_composite(shield, (4, 4))
    return im

def colony_marker_mask_24(mask32):
    im = Image.new("RGBA", (24, 24), TRANSPARENT)
    px = im.load()
    for y in range(24):
        for x in range(24):
            d = math.hypot(x - 11.5, y - 11.5)
            if d <= 11.3:
                px[x, y] = TINTA if d >= 10.1 else (GOLD if d >= 8.7 else PIN_BG)
    im.alpha_composite(mask32.resize((16, 16), Image.NEAREST), (4, 4))
    return im

# ---------------------------------------------------------------- banner texture (banner_v1)
CLOTH_GREY = (220, 220, 220)
BORDER_FACTOR = 0.62

def compose_banner(base, shade, mask32, pri, sec):
    """Exact mirror of banner_v1 compose_banner and of Java ColonyBannerTextureComposer.

    Cloth silhouette is the opaque (220,220,220) region of banner_base, x 10..41, y 18..111.
    Border (primary * 0.62): lx in (0, 31) or y == 18 or the pixel below is outside the cloth.
    Secondary trim: lx in (1, 30) or y in (20, 21) or (y >= 92 and the pixel 3 below is outside).
    Emblem: tinted 32x32 mask at (10, 34). Then cloth RGB *= shade // 255.
    """
    base = base.convert("RGBA")
    shade = shade.convert("RGBA")
    out = base.copy()
    b = base.load(); sh = shade.load(); d = out.load()

    def cloth(x, y):
        return 0 <= x < 64 and 0 <= y < 128 and b[x, y][3] > 0 and b[x, y][:3] == CLOTH_GREY

    role = {}
    for y in range(18, 112):
        for x in range(10, 42):
            if not cloth(x, y):
                continue
            lx = x - 10
            if lx in (0, 31) or y == 18 or not cloth(x, y + 1):
                role[x, y] = "border"
            elif lx in (1, 30) or y in (20, 21) or (y >= 92 and not cloth(x, y + 3)):
                role[x, y] = "sec"
            else:
                role[x, y] = "pri"
    em = tint_mask(mask32, pri, sec).load()
    for my in range(32):
        for mx in range(32):
            c = em[mx, my]
            tx, ty = 10 + mx, 34 + my
            if c[3] and cloth(tx, ty):
                role[tx, ty] = ("rgb", c[:3])
    for (x, y), r in role.items():
        if r == "border":
            col = tuple(int(v * BORDER_FACTOR) for v in pri)
        elif r == "sec":
            col = sec
        elif r == "pri":
            col = pri
        else:
            col = r[1]
        sv = sh[x, y][0]
        d[x, y] = ((col[0] * sv) // 255, (col[1] * sv) // 255, (col[2] * sv) // 255, 255)
    return out

def save_png(img, path, written, palette_colors=None):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    buf = io.BytesIO()
    if palette_colors:
        # Palette PNG (alpha stays 0/255: transparent pixels get one palette slot).
        img = img.convert("RGBA").quantize(colors=palette_colors, method=Image.Quantize.FASTOCTREE,
                                           dither=Image.Dither.NONE)
    img.save(buf, "PNG", optimize=True, compress_level=9)
    data = buf.getvalue()
    if not os.path.exists(path) or open(path, "rb").read() != data:
        open(path, "wb").write(data)
    written.append(path)

def state_name(combo):
    """Block state ids must be Capitalized_Words (asset key format check)."""
    return "_".join(part[:1].upper() + part[1:] for part in combo.split("_"))


def main():
    ap = argparse.ArgumentParser()
    argparse.ArgumentParser().parse_args()

    palette = read_palette()
    patterns = read_patterns()
    masks = load_masks(patterns)
    colors = [(cid, rgb(hx)) for cid, _, hx, _ in palette]
    written = []

    markers_dir = os.path.join(RES, "Common", "UI", "WorldMap", "MapMarkers")
    # building pins: 24 px pin for the world map
    for t in ["town_hall", "house", "builder_hut", "farm", "lumberjack", "warehouse", "courier_hut", "guard_post"]:
        im = Image.open(os.path.join(ART, "markers_24", "marker_%s_24.png" % t)).convert("RGBA")
        save_png(im, os.path.join(markers_dir, "HyColonies_Map_%s.png" % t), written)

    ui_dir = os.path.join(RES, "Common", "UI", "Custom", "Pages", "Flags")
    banners_dir = os.path.join(RES, "Common", "Blocks", "HyColonies", "Banners")
    os.makedirs(banners_dir, exist_ok=True)
    for src_name in ("ColonyBanner.blockymodel", "banner_base_64x128.png", "banner_shade_64x128.png"):
        data = open(os.path.join(BANNER_V1, src_name), "rb").read()
        dst = os.path.join(banners_dir, src_name)
        if not os.path.exists(dst) or open(dst, "rb").read() != data:
            open(dst, "wb").write(data)
        written.append(dst)
    base = Image.open(os.path.join(BANNER_V1, "banner_base_64x128.png"))
    shade = Image.open(os.path.join(BANNER_V1, "banner_shade_64x128.png"))
    old_flags = os.path.join(RES, "Common", "Blocks", "HyColonies", "Flags")
    if os.path.isdir(old_flags):
        import shutil
        shutil.rmtree(old_flags)

    # Lean static fallback. Pre-generated pattern x primary x secondary combinations are NOT shipped:
    # thousands of PNGs made the client asset sync time out. Per-combination emblems wait for the
    # runtime pack (ColonyBannerTextureComposer is the seam).
    import shutil
    for folder in (markers_dir, ui_dir, banners_dir):
        if os.path.isdir(folder):
            for name in os.listdir(folder):
                fp = os.path.join(folder, name)
                if os.path.isfile(fp) and name.endswith('.png') and (
                    name.startswith('HyColonies_Colony_') or name.startswith('Emblem_') or name.startswith('HyColonies_Banner_')):
                    os.remove(fp)

    plain = masks['plain'][0]
    center = Image.open(os.path.join(ART, 'markers_24', 'marker_colony_center_24.png')).convert('RGBA')
    save_png(center, os.path.join(markers_dir, 'HyColonies_Colony.png'), written)

    states = {}
    os.makedirs(ui_dir, exist_ok=True)
    for ptn in patterns:
        m32 = masks[ptn][0]
        mask_dst = os.path.join(banners_dir, 'masks', 'emblem_%s_32.png' % ptn)
        os.makedirs(os.path.dirname(mask_dst), exist_ok=True)
        src_mask = os.path.join(BANNER_V1, 'masks_16', 'emblem_%s_32.png' % ptn)
        if os.path.exists(src_mask):
            data = open(src_mask, 'rb').read()
            if not os.path.exists(mask_dst) or open(mask_dst, 'rb').read() != data:
                open(mask_dst, 'wb').write(data)
            written.append(mask_dst)
        else:
            save_png(m32, mask_dst, written)
        # UI mask shown over the colour swatch on the city plan.
        save_png(m32, os.path.join(ui_dir, 'emblem_%s_32.png' % ptn), written)

    for cid, cc in colors:
        # Solid banner: plain emblem, secondary equal to the colony colour.
        tex = 'HyColonies_Banner_%s.png' % cid
        save_png(compose_banner(base, shade, plain, cc, cc),
                 os.path.join(banners_dir, tex), written)
        states[state_name(cid)] = {
            'CustomModelTexture': [{'Texture': 'Blocks/HyColonies/Banners/' + tex, 'Weight': 1}]
        }

    # default state: plain white banner
    default_combo = "white"

    item = {
        "TranslationProperties": {"Name": "server.items.HyColonies_Colony_Banner.name"},
        "PlayerAnimationsId": "Block",
        "Categories": ["Furniture.Signs"],
        "Icon": "Icons/ItemsGenerated/Furniture_Human_Ruins_Banner.png",
        "Interactions": {"Primary": "Block_Primary", "Secondary": "Block_Secondary"},
        "BlockType": {
            "BlockParticleSetId": "Wood",
            "CustomModel": "Blocks/HyColonies/Banners/ColonyBanner.blockymodel",
            "CustomModelAnimation": "Blocks/Decorative_Sets/Human_Ruins/Banner_Swing.blockyanim",
            "CustomModelTexture": [{"Texture": "Blocks/HyColonies/Banners/HyColonies_Banner_%s.png" % default_combo, "Weight": 1}],
            "DrawType": "Model",
            "Flags": {},
            "Gathering": {"Soft": {"IsWeaponBreakable": False}},
            "Material": "Solid",
            "Opacity": "Transparent",
            "ParticleColor": "#4c4a31",
            "VariantRotation": "NESW",
            "BlockSoundSetId": "Cloth",
            "PhysicalMaterialId": "Wool",
            "Looping": True,
            "HitboxType": "Banner",
            "TextureComputedColor": "#f2f2f2",
            "State": {"Definitions": states},
        },
        "Tags": {"Type": ["Furniture"], "Family": ["Human"]},
        "ItemSoundSetId": "ISS_Items_Cloth",
    }
    ip = os.path.join(RES, "Server", "Item", "Items", "HyColonies", "HyColonies_Colony_Banner.json")
    os.makedirs(os.path.dirname(ip), exist_ok=True)
    txt = json.dumps(item, indent=2) + "\n"
    if not os.path.exists(ip) or open(ip, encoding="utf-8").read() != txt:
        open(ip, "w", encoding="utf-8").write(txt)
    written.append(ip)

    pp = os.path.join(RES, "Server", "HyColonies", "flag_palette.json")
    ptxt = json.dumps({
        "source": "ColonyColor.java",
        "colors": [{"id": c, "name": n, "hex": h, "wool": w} for c, n, h, w in palette],
        "patterns": patterns,
        "generatedPatterns": [p for p in patterns if masks[p][2] == "generated"],
        "shadeFactor": SHADE,
    }, indent=2, ensure_ascii=False) + "\n"
    if not os.path.exists(pp) or open(pp, encoding="utf-8").read() != ptxt:
        open(pp, "w", encoding="utf-8").write(ptxt)
    written.append(pp)

    # language entry for the banner item
    lp = os.path.join(RES, "Server", "Languages", "en-US", "hycolonies.lang")
    lang = open(lp, encoding="utf-8").read()
    if "HyColonies_Colony_Banner.name" not in lang:
        if not lang.endswith("\n"):
            lang += "\n"
        lang += "items.HyColonies_Colony_Banner.name = Colony Banner\n"
        open(lp, "w", encoding="utf-8").write(lang)

    total = sum(os.path.getsize(p) for p in written)
    print("generated %d files, %.2f MB" % (len(written), total / 1e6))
    print("patterns:", ", ".join("%s(%s)" % (p, masks[p][2]) for p in patterns))

if __name__ == "__main__":
    main()
