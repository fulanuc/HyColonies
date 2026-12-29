#!/usr/bin/env python3
"""
Gera os mockups de UI do HyColonies (1920x1080, pixel art nitido sobre fundo de jogo escurecido)
em /workspace/hycolonies/docs/art/ui/mockups/.
"""
import os
import math
from PIL import Image, ImageDraw, ImageFont

OUT_DIR = "/workspace/hycolonies/docs/art/ui/mockups"
FLAGS_DIR = "/workspace/hycolonies/docs/art/flags"
RENDERS_DIR = "/workspace/hycolonies-renders"
os.makedirs(OUT_DIR, exist_ok=True)

W, H = 1920, 1080

# Fontes
F_TITLE = "/usr/share/fonts/truetype/sand-box/google/Solway/Solway-ExtraBold.ttf"
F_BOLD = "/usr/share/fonts/truetype/sand-box/google/Barlow Semi Condensed/BarlowSemiCondensed-Bold.ttf"
F_SEMI = "/usr/share/fonts/truetype/sand-box/google/Barlow Semi Condensed/BarlowSemiCondensed-SemiBold.ttf"
F_MED = "/usr/share/fonts/truetype/sand-box/google/Barlow Semi Condensed/BarlowSemiCondensed-Medium.ttf"
F_MONO = "/usr/share/fonts/truetype/dejavu/DejaVuSansMono-Bold.ttf"

_FONT_CACHE = {}
def font(path, size):
    k = (path, size)
    if k not in _FONT_CACHE:
        _FONT_CACHE[k] = ImageFont.truetype(path, size)
    return _FONT_CACHE[k]

def hex_rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i+2], 16) for i in (0, 2, 4))

def hex_rgba(h, a=255):
    r, g, b = hex_rgb(h)
    return (r, g, b, a)

# ---------------- TEMAS ----------------
THEMES = {
    "A": {
        "name": "Direção A — Pergaminho & Madeira",
        "short": "A: Pergaminho & Madeira",
        "tagline": "Vila artesanal / livro de registros",
        "border_out": "#2A1A10",
        "frame_dark": "#3B2617",
        "frame_mid": "#6B4527",
        "frame_hi": "#9A6A3C",
        "accent": "#C8962E",
        "accent_bright": "#F5D07A",
        "corner": "#4B4F57",
        "corner_hi": "#7B808A",
        "bg": "#E6D6B0",
        "bg_deep": "#D4BF90",
        "header_bg": "#4A2F1C",
        "header_title": "#F5D07A",
        "header_sub": "#D9C398",
        "card": "#EFE3C4",
        "card_hover": "#F7EED8",
        "card_border": "#B89B66",
        "text": "#2A1A10",
        "text_sec": "#5E432C",
        "text_muted": "#7A5D41",
        "tab_bg": "#CBB485",
        "tab_text": "#4A2F1C",
        "tab_act_bg": "#EFE3C4",
        "tab_act_text": "#2A1A10",
        "tab_act_bar": "#9C4332",
        "btn_pri": "#4E6B32",
        "btn_pri_hi": "#6B8E46",
        "btn_pri_lo": "#32471F",
        "btn_gold": "#9C4332",
        "btn_gold_hi": "#C25944",
        "btn_gold_lo": "#6E2E22",
        "btn_sec": "#7A502E",
        "btn_sec_hi": "#9A6A3C",
        "btn_sec_lo": "#4E321C",
        "btn_danger": "#9C4332",
        "btn_text": "#FFF8E8",
        "input_bg": "#F7EED8",
        "input_border": "#8A673D",
        "bar_track": "#C5AE7E",
        "ok": "#3E7A2C",
        "warn": "#B87A14",
        "err": "#B03224",
        "info": "#2C6B9E",
        "light_mode": True,
        "leaves": False,
    },
    "B": {
        "name": "Direção B — Hytale Nativo Dourado",
        "short": "B: Hytale Nativo Dourado",
        "tagline": "Painel escuro quente + ouro HyColonies",
        "border_out": "#0B0F15",
        "frame_dark": "#1D2532",
        "frame_mid": "#2D384B",
        "frame_hi": "#44546E",
        "accent": "#B88B3B",
        "accent_bright": "#F5D07A",
        "corner": "#D4A84F",
        "corner_hi": "#FFE39C",
        "bg": "#171D26",
        "bg_deep": "#11161E",
        "header_bg": "#1E2634",
        "header_title": "#F5D07A",
        "header_sub": "#9AA8B8",
        "card": "#212A38",
        "card_hover": "#2A3547",
        "card_border": "#36455B",
        "text": "#F2F5F9",
        "text_sec": "#C4D1E0",
        "text_muted": "#8E9FB3",
        "tab_bg": "#1A212C",
        "tab_text": "#9AA8B8",
        "tab_act_bg": "#273244",
        "tab_act_text": "#F5D07A",
        "tab_act_bar": "#F5D07A",
        "btn_pri": "#3E6B4F",
        "btn_pri_hi": "#558C69",
        "btn_pri_lo": "#274734",
        "btn_gold": "#A67828",
        "btn_gold_hi": "#D4A84F",
        "btn_gold_lo": "#6E4D16",
        "btn_sec": "#2E3A4D",
        "btn_sec_hi": "#41516B",
        "btn_sec_lo": "#1D2532",
        "btn_danger": "#9C4332",
        "btn_text": "#F7FAFD",
        "input_bg": "#11161E",
        "input_border": "#3B4B63",
        "bar_track": "#121720",
        "ok": "#8FCB6B",
        "warn": "#F3C969",
        "err": "#E06A5A",
        "info": "#8FD3FE",
        "light_mode": False,
        "leaves": False,
    },
    "C": {
        "name": "Direção C — Bosque Kweebec",
        "short": "C: Bosque Kweebec",
        "tagline": "Madeira quente + folhagem e luz âmbar",
        "border_out": "#1A110A",
        "frame_dark": "#3B2617",
        "frame_mid": "#6B4527",
        "frame_hi": "#9A6A3C",
        "accent": "#8A9A3E",
        "accent_bright": "#FFB23A",
        "corner": "#5E6E2A",
        "corner_hi": "#8A9A3E",
        "bg": "#261E16",
        "bg_deep": "#1C150F",
        "header_bg": "#3B2617",
        "header_title": "#FFB23A",
        "header_sub": "#C8B392",
        "card": "#34291E",
        "card_hover": "#423324",
        "card_border": "#5B442E",
        "text": "#F4EAD5",
        "text_sec": "#D5C3A5",
        "text_muted": "#A89374",
        "tab_bg": "#2C2218",
        "tab_text": "#B8A282",
        "tab_act_bg": "#463524",
        "tab_act_text": "#FFB23A",
        "tab_act_bar": "#8A9A3E",
        "btn_pri": "#5E6E2A",
        "btn_pri_hi": "#7D9139",
        "btn_pri_lo": "#3D481B",
        "btn_gold": "#B57322",
        "btn_gold_hi": "#E09A3E",
        "btn_gold_lo": "#754812",
        "btn_sec": "#5A3D24",
        "btn_sec_hi": "#7A5534",
        "btn_sec_lo": "#3B2617",
        "btn_danger": "#9C4332",
        "btn_text": "#FFF8EA",
        "input_bg": "#1B140E",
        "input_border": "#6B4527",
        "bar_track": "#1C150F",
        "ok": "#9ED46A",
        "warn": "#FFB23A",
        "err": "#E06A5A",
        "info": "#8FD3FE",
        "light_mode": False,
        "leaves": True,
    },
}

# ---------------- FUNDO DE JOGO ESCURECIDO ----------------
_BG_CACHE = None
def get_game_backdrop():
    global _BG_CACHE
    if _BG_CACHE is not None:
        return _BG_CACHE.copy()
    # Desenha cena pixel-art 480x270 (x4 NEAREST -> 1920x1080) de uma vila Hytale + HUD discreto
    bw, bh = 480, 270
    bg = Image.new("RGBA", (bw, bh), (20, 32, 46, 255))
    d = ImageDraw.Draw(bg)
    # Ceú gradiente em faixas limpas
    sky_bands = [(26, 46, 68), (34, 62, 86), (48, 84, 106), (72, 112, 126), (104, 138, 136)]
    for i, c in enumerate(sky_bands):
        y0 = i * 26
        d.rectangle([0, y0, bw, y0 + 26], fill=c + (255,))
    # Montanhas ao fundo
    d.polygon([(0, 140), (70, 86), (150, 125), (240, 74), (330, 118), (410, 82), (480, 128), (480, 270), (0, 270)], fill=(38, 56, 66, 255))
    d.polygon([(0, 165), (90, 120), (190, 152), (295, 112), (390, 148), (480, 125), (480, 270), (0, 270)], fill=(45, 70, 56, 255))
    # Chão gramado Emerald Wilds
    d.rectangle([0, 162, bw, bh], fill=(64, 96, 46, 255))
    d.rectangle([0, 195, bw, bh], fill=(54, 82, 40, 255))
    # Estrada de terra
    d.polygon([(195, 270), (285, 270), (255, 175), (225, 175)], fill=(116, 88, 56, 255))
    # Silhuetas de casinhas / árvores Kweebec ao fundo
    for tx, ty in [(38, 150), (68, 158), (112, 152), (365, 150), (412, 156), (448, 148)]:
        d.rectangle([tx-3, ty, tx+3, ty+24], fill=(62, 42, 26, 255))
        d.rectangle([tx-14, ty-18, tx+14, ty+2], fill=(46, 74, 34, 255))
        d.rectangle([tx-10, ty-26, tx+10, ty-14], fill=(62, 92, 42, 255))
    # Casinhas (Prefeitura + Casa)
    # Casa esquerda
    d.rectangle([120, 152, 176, 192], fill=(108, 76, 48, 255))
    d.polygon([(114, 152), (148, 126), (182, 152)], fill=(132, 58, 44, 255))
    d.rectangle([134, 166, 144, 176], fill=(242, 186, 74, 255))  # janela acesa
    d.rectangle([156, 166, 166, 176], fill=(242, 186, 74, 255))
    # Casa direita
    d.rectangle([302, 148, 358, 190], fill=(104, 108, 114, 255))
    d.polygon([(296, 148), (330, 120), (364, 148)], fill=(68, 82, 98, 255))
    d.rectangle([318, 164, 328, 174], fill=(242, 186, 74, 255))
    d.rectangle([338, 164, 348, 174], fill=(242, 186, 74, 255))

    # Se existir um render da Prefeitura, sobrepor sutilmente no fundo direito/esquerdo? Não, cena limpa fica melhor!
    full = bg.resize((W, H), Image.NEAREST)

    # Hotbar discreta do Hytale na base (para contexto de jogo)
    fd = ImageDraw.Draw(full)
    hb_w = 9 * 56 + 16
    hb_x = (W - hb_w) // 2
    hb_y = H - 72
    fd.rectangle([hb_x, hb_y, hb_x + hb_w, hb_y + 56], fill=(18, 24, 34, 200), outline=(64, 78, 98, 220), width=2)
    for i in range(9):
        sx = hb_x + 8 + i * 56
        sel = (i == 0)
        fd.rectangle([sx, hb_y + 6, sx + 48, hb_y + 50], fill=(28, 36, 48, 220), outline=(245, 208, 122, 255) if sel else (52, 64, 82, 220), width=2)
        if sel:
            # Mini City Cane no slot 1
            fd.line([sx+12, hb_y+42, sx+36, hb_y+14], fill=(154, 106, 60, 255), width=4)
            fd.rectangle([sx+30, hb_y+10, sx+40, hb_y+20], fill=(63, 191, 106, 255), outline=(42, 26, 16, 255), width=2)

    # Véu escuro de popup (típico de jogos RPG/Hytale)
    veil = Image.new("RGBA", (W, H), (8, 12, 18, 168))
    full = Image.alpha_composite(full, veil)
    _BG_CACHE = full
    return _BG_CACHE.copy()

# ---------------- MINI ICONES PIXEL ART (16x16 -> x2 NEAREST = 32x32) ----------------
def make_pixel_icon(kind, size=32):
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    ink = (26, 18, 14, 255)
    if kind == "build":  # Martelo
        d.rectangle([7, 6, 9, 14], fill=(154, 106, 60, 255), outline=ink)
        d.rectangle([3, 2, 13, 7], fill=(158, 166, 178, 255), outline=ink)
        d.rectangle([4, 3, 12, 4], fill=(214, 222, 232, 255))
    elif kind == "colonist":  # Colono Kweebec/pessoa
        d.rectangle([5, 2, 10, 7], fill=(230, 192, 140, 255), outline=ink)
        d.rectangle([5, 2, 10, 4], fill=(94, 110, 42, 255), outline=ink)
        d.rectangle([4, 8, 11, 14], fill=(62, 107, 79, 255), outline=ink)
    elif kind == "resource":  # Baú/caixa
        d.rectangle([2, 4, 13, 13], fill=(154, 106, 60, 255), outline=ink)
        d.rectangle([2, 4, 13, 8], fill=(196, 154, 94, 255), outline=ink)
        d.rectangle([6, 7, 9, 10], fill=(245, 208, 122, 255), outline=ink)
    elif kind == "alert":  # Triângulo alerta
        d.polygon([(8, 2), (14, 13), (2, 13)], fill=(224, 106, 90, 255), outline=ink)
        d.rectangle([7, 5, 8, 9], fill=(255, 248, 230, 255))
        d.rectangle([7, 11, 8, 12], fill=(255, 248, 230, 255))
    elif kind == "flag":  # Estandarte
        d.rectangle([3, 2, 4, 14], fill=(196, 154, 94, 255), outline=ink)
        d.polygon([(5, 2), (13, 2), (13, 10), (9, 8), (5, 10)], fill=(156, 67, 50, 255), outline=ink)
        d.rectangle([7, 4, 10, 6], fill=(245, 208, 122, 255))
    elif kind == "wood":
        d.rectangle([2, 3, 13, 12], fill=(138, 90, 50, 255), outline=ink)
        d.line([3, 6, 12, 6], fill=(92, 58, 30, 255))
        d.line([3, 9, 12, 9], fill=(92, 58, 30, 255))
        d.line([3, 4, 12, 4], fill=(176, 124, 74, 255))
    elif kind == "stone":
        d.rectangle([2, 3, 13, 13], fill=(140, 143, 147, 255), outline=ink)
        d.rectangle([3, 4, 8, 7], fill=(185, 188, 190, 255))
        d.rectangle([9, 8, 12, 12], fill=(104, 108, 114, 255))
    elif kind == "glass":
        d.rectangle([2, 2, 13, 13], fill=(116, 186, 224, 255), outline=ink)
        d.line([4, 4, 7, 4], fill=(224, 244, 255, 255))
        d.line([4, 5, 4, 8], fill=(224, 244, 255, 255))
        d.rectangle([2, 7, 13, 8], fill=(92, 64, 38, 255))
        d.rectangle([7, 2, 8, 13], fill=(92, 64, 38, 255))
    elif kind == "slate":
        d.polygon([(2, 12), (8, 3), (14, 12)], fill=(78, 92, 110, 255), outline=ink)
        d.line([8, 4, 12, 11], fill=(118, 134, 156, 255))
    elif kind == "wheat":
        d.rectangle([3, 4, 12, 12], fill=(218, 178, 74, 255), outline=ink)
        d.line([3, 7, 12, 7], fill=(168, 126, 42, 255))
        d.line([3, 10, 12, 10], fill=(168, 126, 42, 255))
        d.rectangle([6, 4, 9, 12], fill=(156, 67, 50, 255))
    elif kind == "iron":
        d.polygon([(3, 11), (6, 5), (12, 5), (13, 11)], fill=(154, 162, 174, 255), outline=ink)
        d.line([6, 6, 11, 6], fill=(220, 226, 236, 255))
    elif kind == "lantern":
        d.rectangle([5, 4, 10, 12], fill=(255, 178, 58, 255), outline=ink)
        d.rectangle([4, 3, 11, 4], fill=(75, 79, 87, 255), outline=ink)
        d.rectangle([4, 12, 11, 13], fill=(75, 79, 87, 255), outline=ink)
        d.rectangle([7, 6, 8, 9], fill=(255, 240, 180, 255))
    elif kind == "cane":
        d.line([3, 13, 11, 5], fill=(154, 106, 60, 255), width=2)
        d.rectangle([9, 2, 14, 7], fill=(63, 191, 106, 255), outline=ink)
        d.rectangle([10, 3, 11, 4], fill=(168, 245, 192, 255))
    else:
        d.rectangle([3, 3, 12, 12], fill=(245, 208, 122, 255), outline=ink)
    return im.resize((size, size), Image.NEAREST)

def load_marker(name, size=32):
    p = os.path.join(FLAGS_DIR, "markers_32", f"marker_{name}_32.png")
    if os.path.exists(p):
        im = Image.open(p).convert("RGBA")
        if im.size != (size, size):
            im = im.resize((size, size), Image.NEAREST)
        return im
    return make_pixel_icon("build", size)

def shade(rgb, factor):
    return tuple(max(0, min(255, int(c * factor))) for c in rgb)

def render_emblem_banner(emblem_name, pri_hex, sec_hex, size=64, banner_shape=False):
    """Carrega a mascara RGB real de /workspace/hycolonies/docs/art/flags/masks_64 e tinge:
    R=(255,0,0) primaria, B=(0,0,255) sombra primaria, G=(0,255,0) secundaria,
    C=(0,255,255) brilho secundaria, (42,26,16) contorno."""
    p64 = os.path.join(FLAGS_DIR, "masks_64", f"emblem_{emblem_name}_64.png")
    p32 = os.path.join(FLAGS_DIR, "masks_32", f"emblem_{emblem_name}_32.png")
    p = p64 if os.path.exists(p64) else p32
    pr = hex_rgb(pri_hex)
    pr_lo = shade(pr, 0.72)
    sc = hex_rgb(sec_hex)
    sc_hi = shade(sc, 1.18)
    if os.path.exists(p):
        mask = Image.open(p).convert("RGBA")
        out = Image.new("RGBA", mask.size, (0, 0, 0, 0))
        px_m = mask.load()
        px_o = out.load()
        mw, mh = mask.size
        for y in range(mh):
            for x in range(mw):
                r, g, b, a = px_m[x, y]
                if a < 128:
                    continue
                if r > 200 and g < 50 and b < 50:
                    px_o[x, y] = pr + (255,)
                elif b > 200 and r < 50 and g < 50:
                    px_o[x, y] = pr_lo + (255,)
                elif g > 200 and r < 50 and b < 50:
                    px_o[x, y] = sc + (255,)
                elif g > 200 and b > 200 and r < 50:
                    px_o[x, y] = sc_hi + (255,)
                else:
                    px_o[x, y] = (r, g, b, a)
        out = out.resize((size, size), Image.NEAREST)
    else:
        out = Image.new("RGBA", (size, size), pr + (255,))
    if not banner_shape:
        return out
    # Estandarte vertical pendurado com ponta em V
    bw = size
    bh = int(size * 1.40)
    b_im = Image.new("RGBA", (bw + 16, bh + 18), (0, 0, 0, 0))
    bd = ImageDraw.Draw(b_im)
    # Haste superior de madeira/ouro
    bd.rectangle([0, 4, bw + 15, 14], fill=(154, 106, 60, 255), outline=(26, 18, 12, 255), width=2)
    bd.rectangle([2, 6, bw + 13, 8], fill=(214, 168, 102, 255))
    # Corpo do pano
    x0, y0 = 8, 14
    poly = [(x0, y0), (x0 + bw, y0), (x0 + bw, y0 + bh - 24), (x0 + bw // 2, y0 + bh), (x0, y0 + bh - 24)]
    bd.polygon(poly, fill=pr + (255,), outline=(26, 18, 12, 255))
    # Colar o emblema real centralizado (transparente fora do escudo)
    emb_s = int(bw * 0.86)
    emb = out.resize((emb_s, emb_s), Image.NEAREST)
    b_im.paste(emb, (x0 + (bw - emb_s) // 2, y0 + 12), emb)
    # Brilho/sombra lateral e contorno
    bd.line([(x0+2, y0+2), (x0+2, y0+bh-26)], fill=(255, 255, 255, 50), width=3)
    bd.line([(x0+bw-3, y0+2), (x0+bw-3, y0+bh-26)], fill=(0, 0, 0, 70), width=3)
    bd.polygon(poly, outline=(26, 18, 12, 255), width=3)
    return b_im

# ---------------- PRIMITIVAS DE UI PIXEL-ART ----------------
def draw_9slice_box(im, rect, fill, border_out, border_hi, border_lo, width=2):
    d = ImageDraw.Draw(im)
    x0, y0, x1, y1 = rect
    d.rectangle([x0, y0, x1, y1], fill=hex_rgba(fill), outline=hex_rgba(border_out), width=width)
    # Chanfro interno (luz cima-esquerda, sombra baixo-direita)
    d.line([(x0+width, y0+width), (x1-width, y0+width)], fill=hex_rgba(border_hi), width=2)
    d.line([(x0+width, y0+width), (x0+width, y1-width)], fill=hex_rgba(border_hi), width=2)
    d.line([(x0+width, y1-width), (x1-width, y1-width)], fill=hex_rgba(border_lo), width=2)
    d.line([(x1-width, y0+width), (x1-width, y1-width)], fill=hex_rgba(border_lo), width=2)

def draw_window(im, T, rect, title, subtitle="", icon_img=None):
    """Desenha o popup completo (sombra, moldura 9-slice, cantoneiras, cabeçalho, botão X)."""
    d = ImageDraw.Draw(im)
    x0, y0, x1, y1 = rect

    # Sombra projetada em degraus (pixel limpa)
    d.rectangle([x0+8, y0+10, x1+8, y1+10], fill=(0, 0, 0, 120))
    d.rectangle([x0+4, y0+5, x1+4, y1+5], fill=(0, 0, 0, 140))

    # Moldura externa (6px)
    d.rectangle([x0, y0, x1, y1], fill=hex_rgba(T["frame_mid"]), outline=hex_rgba(T["border_out"]), width=3)
    d.line([(x0+3, y0+3), (x1-3, y0+3)], fill=hex_rgba(T["frame_hi"]), width=2)
    d.line([(x0+3, y0+3), (x0+3, y1-3)], fill=hex_rgba(T["frame_hi"]), width=2)
    d.line([(x0+3, y1-3), (x1-3, y1-3)], fill=hex_rgba(T["frame_dark"]), width=2)
    d.line([(x1-3, y0+3), (x1-3, y1-3)], fill=hex_rgba(T["frame_dark"]), width=2)

    # Filete dourado / destaque interno
    ix0, iy0, ix1, iy1 = x0+8, y0+8, x1-8, y1-8
    d.rectangle([ix0, iy0, ix1, iy1], fill=hex_rgba(T["bg"]), outline=hex_rgba(T["accent"]), width=2)

    # Textura sutil de pergaminho na Direção A (linhas horizontais super discretas)
    if T["light_mode"]:
        for yy in range(iy0 + 70, iy1 - 6, 12):
            d.line([(ix0+4, yy), (ix1-4, yy)], fill=hex_rgba(T["bg_deep"], 55), width=1)

    # Ornamento superior e inferior (estilo Hytale @DecoratedContainer)
    cx = (x0 + x1) // 2
    d.polygon([(cx-110, y0), (cx-94, y0-10), (cx+94, y0-10), (cx+110, y0)], fill=hex_rgba(T["frame_mid"]), outline=hex_rgba(T["border_out"]), width=2)
    d.line([(cx-90, y0-6), (cx+90, y0-6)], fill=hex_rgba(T["accent_bright"]), width=2)
    d.polygon([(cx-84, y1), (cx-70, y1+8), (cx+70, y1+8), (cx+84, y1)], fill=hex_rgba(T["frame_mid"]), outline=hex_rgba(T["border_out"]), width=2)

    # Cantoneiras nos 4 cantos
    for (kx, ky, dx, dy) in [(x0, y0, 1, 1), (x1, y0, -1, 1), (x0, y1, 1, -1), (x1, y1, -1, -1)]:
        pts = [(kx, ky), (kx + dx*22, ky), (kx + dx*22, ky + dy*8), (kx + dx*8, ky + dy*8), (kx + dx*8, ky + dy*22), (kx, ky + dy*22)]
        d.polygon(pts, fill=hex_rgba(T["corner"]), outline=hex_rgba(T["border_out"]), width=2)
        d.rectangle([min(kx, kx+dx*6)+2, min(ky, ky+dy*6)+2, max(kx, kx+dx*6)-2, max(ky, ky+dy*6)-2], fill=hex_rgba(T["corner_hi"]))

    # Folhinhas Kweebec na Direção C
    if T["leaves"]:
        for (lx, ly) in [(x0+24, y0+4), (x1-40, y0+4), (x0+24, y1-14), (x1-40, y1-14)]:
            d.rectangle([lx, ly, lx+10, ly+8], fill=(94, 110, 42, 255), outline=(26, 17, 10, 255), width=2)
            d.rectangle([lx+8, ly-4, lx+16, ly+4], fill=(138, 154, 62, 255), outline=(26, 17, 10, 255), width=2)

    # Cabeçalho (altura 64px)
    hx0, hy0, hx1, hy1 = ix0+2, iy0+2, ix1-2, iy0+66
    d.rectangle([hx0, hy0, hx1, hy1], fill=hex_rgba(T["header_bg"]))
    d.line([(hx0, hy1), (hx1, hy1)], fill=hex_rgba(T["accent"]), width=2)

    tx = hx0 + 22
    if icon_img is not None:
        ic = icon_img.resize((40, 40), Image.NEAREST)
        im.paste(ic, (hx0 + 18, hy0 + 12), ic)
        tx = hx0 + 70

    # Título + Subtítulo
    f_t = font(F_TITLE, 24)
    d.text((tx+2, hy0+10+2), title, font=f_t, fill=(0, 0, 0, 150))
    d.text((tx, hy0+10), title, font=f_t, fill=hex_rgba(T["header_title"]))
    if subtitle:
        f_s = font(F_MED, 15)
        d.text((tx, hy0+40), subtitle, font=f_s, fill=hex_rgba(T["header_sub"]))

    # Botão fechar X (36x36)
    bx0, by0, bx1, by1 = hx1 - 50, hy0 + 14, hx1 - 14, hy0 + 50
    draw_9slice_box(im, (bx0, by0, bx1, by1), T["btn_danger"], T["border_out"], "#C96653", "#6E2E22", width=2)
    d.text((bx0 + 11, by0 + 4), "X", font=font(F_BOLD, 22), fill=hex_rgba(T["btn_text"]))

    return (ix0 + 18, hy1 + 14, ix1 - 18, iy1 - 16)

def draw_tabs(im, T, x0, y0, x1, tabs, active_idx):
    d = ImageDraw.Draw(im)
    th = 40
    cur_x = x0
    d.line([(x0, y0 + th), (x1, y0 + th)], fill=hex_rgba(T["card_border"]), width=2)
    for i, label in enumerate(tabs):
        f = font(F_BOLD if i == active_idx else F_SEMI, 16)
        tw = int(d.textlength(label, font=f)) + 34
        tw = max(tw, 108)
        act = (i == active_idx)
        bg = T["tab_act_bg"] if act else T["tab_bg"]
        tc = T["tab_act_text"] if act else T["tab_text"]
        d.rectangle([cur_x, y0, cur_x + tw, y0 + th], fill=hex_rgba(bg), outline=hex_rgba(T["card_border"]), width=2)
        if act:
            d.rectangle([cur_x + 2, y0 + th - 4, cur_x + tw - 2, y0 + th], fill=hex_rgba(T["tab_act_bar"]))
        d.text((cur_x + (tw - d.textlength(label, font=f)) // 2, y0 + 10), label, font=f, fill=hex_rgba(tc))
        cur_x += tw + 6
    return y0 + th + 14

def draw_card(im, T, rect, hovered=False):
    d = ImageDraw.Draw(im)
    x0, y0, x1, y1 = rect
    bg = T["card_hover"] if hovered else T["card"]
    bd = T["accent"] if hovered else T["card_border"]
    d.rectangle([x0, y0, x1, y1], fill=hex_rgba(bg), outline=hex_rgba(bd), width=2)

def draw_button(im, T, rect, label, variant="sec", font_size=16):
    d = ImageDraw.Draw(im)
    x0, y0, x1, y1 = rect
    if variant == "pri":
        bg, hi, lo = T["btn_pri"], T["btn_pri_hi"], T["btn_pri_lo"]
    elif variant == "gold":
        bg, hi, lo = T["btn_gold"], T["btn_gold_hi"], T["btn_gold_lo"]
    elif variant == "danger":
        bg, hi, lo = T["btn_danger"], "#C96653", "#6E2E22"
    else:
        bg, hi, lo = T["btn_sec"], T["btn_sec_hi"], T["btn_sec_lo"]
    draw_9slice_box(im, rect, bg, T["border_out"], hi, lo, width=2)
    f = font(F_BOLD, font_size)
    tw = d.textlength(label, font=f)
    tx = x0 + (x1 - x0 - tw) // 2
    ty = y0 + (y1 - y0 - font_size) // 2 - 2
    d.text((tx+1, ty+1), label, font=f, fill=(0, 0, 0, 140))
    d.text((tx, ty), label, font=f, fill=hex_rgba(T["btn_text"]))

def draw_chip(im, T, x, y, label, active=False, color=None):
    d = ImageDraw.Draw(im)
    f = font(F_BOLD if active else F_SEMI, 15)
    w = int(d.textlength(label, font=f)) + 26
    h = 32
    bg = (color if color else T["btn_gold"]) if active else T["card"]
    bd = T["accent_bright"] if active else T["card_border"]
    tc = T["btn_text"] if active else T["text_sec"]
    d.rectangle([x, y, x + w, y + h], fill=hex_rgba(bg), outline=hex_rgba(bd), width=2)
    d.text((x + 13, y + 7), label, font=f, fill=hex_rgba(tc))
    return x + w + 8

def draw_badge(im, T, x, y, label, color_hex):
    d = ImageDraw.Draw(im)
    f = font(F_BOLD, 13)
    w = int(d.textlength(label, font=f)) + 16
    h = 24
    r, g, b = hex_rgb(color_hex)
    fill_bg = (r, g, b, 45) if not T["light_mode"] else (r, g, b, 38)
    d.rectangle([x, y, x + w, y + h], fill=fill_bg, outline=(r, g, b, 230), width=2)
    d.text((x + 8, y + 4), label, font=f, fill=(r, g, b, 255))
    return x + w + 6

def draw_bar(im, T, rect, pct, fill_hex):
    d = ImageDraw.Draw(im)
    x0, y0, x1, y1 = rect
    d.rectangle([x0, y0, x1, y1], fill=hex_rgba(T["bar_track"]), outline=hex_rgba(T["border_out"]), width=2)
    fw = max(0, int((x1 - x0 - 4) * max(0.0, min(1.0, pct))))
    if fw > 0:
        d.rectangle([x0+2, y0+2, x0+2+fw, y1-2], fill=hex_rgba(fill_hex))
        # brilho 2px no topo
        r, g, b = hex_rgb(fill_hex)
        hi = (min(255, r+40), min(255, g+40), min(255, b+40), 255)
        d.line([(x0+2, y0+3), (x0+2+fw, y0+3)], fill=hi, width=2)

# ---------------- TELAS ----------------

def render_prefeitura(theme_key, out_path):
    T = THEMES[theme_key]
    im = get_game_backdrop()
    d = ImageDraw.Draw(im)
    win = (430, 145, 1490, 935)
    cx0, cy0, cx1, cy1 = draw_window(
        im, T, win,
        "PREFEITURA — VALE VERDE",
        "Colônia Nível 3 · Emerald Wilds · Fundada no Dia 1",
        icon_img=load_marker("town_hall", 40),
    )

    tabs = ["Visão Geral", "Prédios (12)", "Colonos (14)", "Armazém", "Planta", "Bandeira", "Log"]
    y = draw_tabs(im, T, cx0, cy0, cx1, tabs, 0)

    # Topo: 4 KPIs + Estandarte à direita
    banner_col_w = 180
    left_x1 = cx1 - banner_col_w - 14
    kpi_w = (left_x1 - cx0 - 24) // 4
    kpis = [
        ("POPULAÇÃO", "14 / 18", "4 vagas livres", T["ok"]),
        ("PRÉDIOS", "12 ativos", "2 em construção", T["warn"]),
        ("FELICIDADE", "86%", "Boa moral", T["info"]),
        ("ALERTAS", "2 avisos", "Falta ardósia", T["err"]),
    ]
    for i, (k_lbl, k_val, k_sub, k_col) in enumerate(kpis):
        kx0 = cx0 + i * (kpi_w + 8)
        draw_card(im, T, (kx0, y, kx0 + kpi_w, y + 104))
        d.text((kx0 + 14, y + 12), k_lbl, font=font(F_BOLD, 13), fill=hex_rgba(T["text_muted"]))
        d.text((kx0 + 14, y + 34), k_val, font=font(F_BOLD, 28), fill=hex_rgba(k_col))
        d.text((kx0 + 14, y + 74), k_sub, font=font(F_MED, 14), fill=hex_rgba(T["text_sec"]))

    # Card do estandarte à direita
    bx0 = left_x1 + 14
    draw_card(im, T, (bx0, y, cx1, y + 236))
    d.text((bx0 + 16, y + 12), "BANDEIRA", font=font(F_BOLD, 14), fill=hex_rgba(T["text_muted"]))
    banner = render_emblem_banner("tree", "#3E6B4F", "#F5D07A", size=96, banner_shape=True)
    im.paste(banner, (bx0 + (banner_col_w - banner.width) // 2, y + 36), banner)
    draw_button(im, T, (bx0 + 18, y + 196, cx1 - 18, y + 228), "Editar", "sec", 14)

    # Obras em andamento (esquerda, abaixo dos KPIs)
    oy = y + 118
    draw_card(im, T, (cx0, oy, left_x1, oy + 244))
    d.text((cx0 + 16, oy + 12), "OBRAS E ATIVIDADES EM ANDAMENTO", font=font(F_BOLD, 15), fill=hex_rgba(T["accent_bright"] if not T["light_mode"] else T["text"]))
    obras = [
        ("builder_hut", "Cabana do Construtor (Nv. 2 -> 3)", "Construtor: Breno · Faltam 12 ardósias", 0.68, T["warn"]),
        ("warehouse", "Armazém Central (Nv. 3 -> 4)", "Construtor: Clara · Todos os materiais prontos", 0.92, T["ok"]),
        ("courier_hut", "Posto do Entregador (Nv. 2)", "Entregador: Téo · 3 entregas na fila", 1.0, T["info"]),
    ]
    ry = oy + 46
    for m_id, name, desc, pct, col in obras:
        ic = load_marker(m_id, 36)
        im.paste(ic, (cx0 + 16, ry + 8), ic)
        d.text((cx0 + 64, ry + 4), name, font=font(F_BOLD, 16), fill=hex_rgba(T["text"]))
        d.text((cx0 + 64, ry + 26), desc, font=font(F_MED, 14), fill=hex_rgba(T["text_sec"]))
        draw_bar(im, T, (left_x1 - 210, ry + 16, left_x1 - 16, ry + 32), pct, col)
        d.text((left_x1 - 210, ry + 36), f"{int(pct*100)}%", font=font(F_BOLD, 13), fill=hex_rgba(col))
        ry += 62

    # Alertas recentes à direita abaixo da bandeira
    ay = y + 250
    draw_card(im, T, (bx0, ay, cx1, oy + 244))
    d.text((bx0 + 14, ay + 10), "RESUMO RÁPIDO", font=font(F_BOLD, 14), fill=hex_rgba(T["text_muted"]))
    d.text((bx0 + 14, ay + 36), "Estoque: 74% cheio", font=font(F_SEMI, 14), fill=hex_rgba(T["text"]))
    d.text((bx0 + 14, ay + 58), "Comida: 18 dias", font=font(F_SEMI, 14), fill=hex_rgba(T["ok"]))
    d.text((bx0 + 14, ay + 80), "Guardas: 2 ativos", font=font(F_SEMI, 14), fill=hex_rgba(T["info"]))

    # Eventos recentes (faixa inferior)
    ey = oy + 258
    draw_card(im, T, (cx0, ey, cx1, cy1 - 56))
    d.text((cx0 + 16, ey + 10), "ÚLTIMOS EVENTOS", font=font(F_BOLD, 14), fill=hex_rgba(T["text_muted"]))
    evts = [
        ("alert", "08:14", "Cabana do Construtor aguarda 12× Telha de Ardósia no Armazém.", T["err"]),
        ("build", "08:02", "Armazém Central avançou para 92% da melhoria Nível 4.", T["ok"]),
        ("colonist", "07:45", "Novo colono recrutado: Lia (Fazendeira) — alocada na Fazenda Sul.", T["info"]),
    ]
    ey2 = ey + 36
    for kind, ts, txt, col in evts:
        ic = make_pixel_icon(kind, 22)
        im.paste(ic, (cx0 + 16, ey2 + 2), ic)
        d.text((cx0 + 46, ey2 + 2), ts, font=font(F_MONO, 13), fill=hex_rgba(T["text_muted"]))
        d.text((cx0 + 104, ey2 + 1), txt, font=font(F_MED, 15), fill=hex_rgba(T["text"]))
        ey2 += 32

    # Rodapé de ações
    by = cy1 - 44
    draw_button(im, T, (cx0, by, cx0 + 190, cy1), "Construir Prédio", "gold", 16)
    draw_button(im, T, (cx0 + 202, by, cx0 + 372, cy1), "Visão Aérea", "pri", 16)
    draw_button(im, T, (cx0 + 384, by, cx0 + 544, cy1), "Abrir Planta", "sec", 16)
    draw_button(im, T, (cx1 - 150, by, cx1, cy1), "Atualizar", "sec", 16)

    im.save(out_path)

def render_log_eventos(theme_key, out_path):
    T = THEMES[theme_key]
    im = get_game_backdrop()
    d = ImageDraw.Draw(im)
    win = (430, 145, 1490, 935)
    cx0, cy0, cx1, cy1 = draw_window(
        im, T, win,
        "LOG DE EVENTOS — VALE VERDE",
        "Histórico da colônia · Horário de Brasília (UTC-3)",
        icon_img=make_pixel_icon("flag", 40),
    )
    tabs = ["Visão Geral", "Prédios (12)", "Colonos (14)", "Armazém", "Planta", "Bandeira", "Log"]
    y = draw_tabs(im, T, cx0, cy0, cx1, tabs, 6)

    # Barra de filtros (chips) + campo de busca
    fx = cx0
    fx = draw_chip(im, T, fx, y, "Todos (48)", active=True)
    fx = draw_chip(im, T, fx, y, "Obras (16)")
    fx = draw_chip(im, T, fx, y, "Colonos (12)")
    fx = draw_chip(im, T, fx, y, "Recursos (14)")
    fx = draw_chip(im, T, fx, y, "Alertas (6)")

    # Campo de busca à direita
    sx0 = cx1 - 240
    d.rectangle([sx0, y, cx1, y + 32], fill=hex_rgba(T["input_bg"]), outline=hex_rgba(T["input_border"]), width=2)
    d.text((sx0 + 12, y + 7), "Buscar no log...", font=font(F_MED, 15), fill=hex_rgba(T["text_muted"]))

    y += 46
    rows = [
        ("alert", "ALERTA", T["err"], "Dia 14 · 08:14", "Cabana do Construtor pausou a obra Nv. 3", "Faltam 12× Telha de Ardósia e 4× Vidro no Armazém Central."),
        ("build", "OBRA", T["ok"], "Dia 14 · 08:02", "Armazém Central atingiu 92% da melhoria (Nv. 4)", "Construtora Clara concluiu a cobertura de ardósia."),
        ("resource", "RECURSO", T["warn"], "Dia 14 · 07:51", "Entregador Téo entregou 32× Tábua de Carvalho", "Origem: Acampamento de Lenhador -> Destino: Armazém Central."),
        ("colonist", "COLONO", T["info"], "Dia 14 · 07:45", "Nova colona chegou à vila: Lia (Fazendeira)", "Alocada automaticamente na Fazenda Sul (Nv. 2) e Casa em L #2."),
        ("flag", "MARCO", T["accent_bright"] if not T["light_mode"] else T["accent"], "Dia 14 · 07:30", "Bandeira da colônia atualizada", "Padrão: Árvore · Cores: Verde-Floresta e Ouro HyColonies."),
        ("build", "OBRA", T["ok"], "Dia 14 · 07:12", "Casa em L #2 concluída (Nível 2)", "+2 vagas de moradia disponíveis na colônia."),
        ("resource", "RECURSO", T["warn"], "Dia 14 · 06:58", "Pedido #104 criado pelo Ferreiro", "Solicitou 16× Lingote de Ferro para ferramentas dos colonos."),
        ("alert", "ALERTA", T["err"], "Dia 13 · 21:40", "Invasão repelida no Posto de Guarda Norte", "Guardas Mateus e Caio venceram 3 saqueadores sem baixas."),
    ]
    row_h = 62
    for idx, (kind, tag, col, ts, title_r, sub_r) in enumerate(rows):
        ry0 = y + idx * (row_h + 6)
        if ry0 + row_h > cy1 - 54:
            break
        draw_card(im, T, (cx0, ry0, cx1, ry0 + row_h), hovered=(idx == 0))
        # Barra lateral de cor semântica
        d.rectangle([cx0 + 2, ry0 + 2, cx0 + 8, ry0 + row_h - 2], fill=hex_rgba(col))
        ic = make_pixel_icon(kind, 32)
        im.paste(ic, (cx0 + 20, ry0 + 15), ic)
        d.text((cx0 + 64, ry0 + 9), title_r, font=font(F_BOLD, 16), fill=hex_rgba(T["text"]))
        d.text((cx0 + 64, ry0 + 33), sub_r, font=font(F_MED, 14), fill=hex_rgba(T["text_sec"]))
        # Badge + Timestamp à direita
        draw_badge(im, T, cx1 - 245, ry0 + 18, tag, col)
        d.text((cx1 - 140, ry0 + 21), ts, font=font(F_MONO, 13), fill=hex_rgba(T["text_muted"]))

    # Paginação no rodapé
    by = cy1 - 42
    draw_button(im, T, (cx0, by, cx0 + 130, cy1), "< Anterior", "sec", 15)
    pg_t = "Página 1 de 6 (48 eventos)"
    d.text(((cx0 + cx1 - d.textlength(pg_t, font=font(F_SEMI, 15)))//2, by + 10), pg_t, font=font(F_SEMI, 15), fill=hex_rgba(T["text_sec"]))
    draw_button(im, T, (cx1 - 290, by, cx1 - 150, cy1), "Próxima ->", "sec", 15)
    draw_button(im, T, (cx1 - 138, by, cx1, cy1), "Atualizar", "pri", 15)

    im.save(out_path)

def render_lista_predios(out_path):
    T = THEMES["B"]
    im = get_game_backdrop()
    d = ImageDraw.Draw(im)
    win = (430, 145, 1490, 935)
    cx0, cy0, cx1, cy1 = draw_window(
        im, T, win,
        "PRÉDIOS DA COLÔNIA — VALE VERDE",
        "12 construções · 10 operacionais · 2 em obra",
        icon_img=load_marker("house", 40),
    )
    tabs = ["Visão Geral", "Prédios (12)", "Colonos (14)", "Armazém", "Planta", "Bandeira", "Log"]
    y = draw_tabs(im, T, cx0, cy0, cx1, tabs, 1)

    fx = cx0
    fx = draw_chip(im, T, fx, y, "Todos (12)", active=True)
    fx = draw_chip(im, T, fx, y, "Moradia (4)")
    fx = draw_chip(im, T, fx, y, "Produção (4)")
    fx = draw_chip(im, T, fx, y, "Logística (2)")
    fx = draw_chip(im, T, fx, y, "Defesa (2)")
    draw_button(im, T, (cx1 - 190, y - 2, cx1, y + 34), "+ Novo Prédio", "gold", 15)

    y += 48
    buildings = [
        ("town_hall", "Prefeitura", "Estilo: Medieval · Centro (X: 120, Z: -44)", "Nv. 3 / 4", "OPERACIONAL", T["ok"], None),
        ("builder_hut", "Cabana do Construtor #1", "Trabalhador: Breno · Faltam 12 ardósias", "Nv. 2 -> 3", "EM OBRA 68%", T["warn"], 0.68),
        ("warehouse", "Armazém Central", "Capacidade: 74% · 3 pedidos pendentes", "Nv. 3 -> 4", "EM OBRA 92%", T["ok"], 0.92),
        ("farm", "Fazenda Sul", "Trabalhadora: Lia · Produção: 24 trigo/dia", "Nv. 2 / 4", "OPERACIONAL", T["ok"], None),
        ("lumberjack", "Acampamento de Lenhador", "Trabalhador: Dário · Produção: 36 madeira/dia", "Nv. 2 / 4", "OPERACIONAL", T["ok"], None),
        ("courier_hut", "Posto do Entregador", "Trabalhador: Téo · Variante: Posto", "Nv. 2 / 4", "OPERACIONAL", T["info"], None),
        ("house", "Casa em L #2", "Moradores: Lia, Téo (2/2 vagas)", "Nv. 2 / 4", "OPERACIONAL", T["ok"], None),
    ]
    rh = 72
    for idx, (m_id, name, sub, lvl, st_lbl, st_col, pct) in enumerate(buildings):
        ry0 = y + idx * (rh + 8)
        if ry0 + rh > cy1 - 50:
            break
        draw_card(im, T, (cx0, ry0, cx1, ry0 + rh), hovered=(idx == 1))
        ic = load_marker(m_id, 44)
        im.paste(ic, (cx0 + 16, ry0 + 14), ic)
        d.text((cx0 + 74, ry0 + 12), name, font=font(F_BOLD, 17), fill=hex_rgba(T["text"]))
        d.text((cx0 + 74, ry0 + 38), sub, font=font(F_MED, 14), fill=hex_rgba(T["text_sec"]))
        # Nível + Status
        draw_badge(im, T, cx1 - 375, ry0 + 23, lvl, T["accent_bright"])
        draw_badge(im, T, cx1 - 275, ry0 + 23, st_lbl, st_col)
        if pct is not None:
            draw_bar(im, T, (cx1 - 275, ry0 + 52, cx1 - 145, ry0 + 62), pct, st_col)
        draw_button(im, T, (cx1 - 126, ry0 + 18, cx1 - 14, ry0 + 54), "Inspecionar", "sec" if idx != 1 else "pri", 14)

    by = cy1 - 42
    d.text((cx0, by + 10), "Dica: clique em Inspecionar para ver materiais, melhorar o nível ou destacar a prévia 3D.", font=font(F_MED, 14), fill=hex_rgba(T["text_muted"]))
    draw_button(im, T, (cx1 - 140, by, cx1, cy1), "Voltar", "sec", 15)
    im.save(out_path)

def render_inspetor_predio(out_path):
    T = THEMES["B"]
    im = get_game_backdrop()
    d = ImageDraw.Draw(im)
    win = (410, 145, 1510, 935)
    cx0, cy0, cx1, cy1 = draw_window(
        im, T, win,
        "INSPETOR — CABANA DO CONSTRUTOR #1",
        "Pegada: 9×9×8 · Estilo: Medieval / Madeira · Coordenadas: X 134, Y 64, Z -32",
        icon_img=load_marker("builder_hut", 40),
    )

    # Coluna esquerda (42%) e direita (58%)
    mid_x = cx0 + 420
    # Card 1 Esquerda: Resumo + Nível + Progresso
    draw_card(im, T, (cx0, cy0, mid_x, cy0 + 260))
    d.text((cx0 + 16, cy0 + 14), "ESTADO DA CONSTRUÇÃO", font=font(F_BOLD, 14), fill=hex_rgba(T["text_muted"]))
    draw_badge(im, T, cx0 + 16, cy0 + 42, "NÍVEL 2 -> 3", T["accent_bright"])
    draw_badge(im, T, cx0 + 132, cy0 + 42, "EM OBRA (68%)", T["warn"])
    draw_bar(im, T, (cx0 + 16, cy0 + 82, mid_x - 16, cy0 + 102), 0.68, T["warn"])
    d.text((cx0 + 16, cy0 + 114), "Blocos colocados: 184 / 270", font=font(F_SEMI, 15), fill=hex_rgba(T["text"]))
    d.text((cx0 + 16, cy0 + 140), "Integridade: 100% (sem danos)", font=font(F_MED, 15), fill=hex_rgba(T["ok"]))
    d.text((cx0 + 16, cy0 + 166), "Variante: Galpão com Andaime", font=font(F_MED, 15), fill=hex_rgba(T["text_sec"]))
    d.text((cx0 + 16, cy0 + 192), "Rotação: 90° (Leste) · Espelho: Não", font=font(F_MED, 14), fill=hex_rgba(T["text_muted"]))
    draw_button(im, T, (cx0 + 16, cy0 + 216, mid_x - 16, cy0 + 248), "Mostrar Prévia 3D no Mundo", "sec", 14)

    # Card 2 Esquerda: Trabalhador alocado
    wy = cy0 + 274
    draw_card(im, T, (cx0, wy, mid_x, wy + 184))
    d.text((cx0 + 16, wy + 14), "TRABALHADOR ALOCADO", font=font(F_BOLD, 14), fill=hex_rgba(T["text_muted"]))
    ic_c = make_pixel_icon("colonist", 44)
    im.paste(ic_c, (cx0 + 18, wy + 48), ic_c)
    d.text((cx0 + 74, wy + 46), "Breno — Construtor Nv. 4", font=font(F_BOLD, 17), fill=hex_rgba(T["text"]))
    d.text((cx0 + 74, wy + 70), "Status: Aguardando telhas de ardósia", font=font(F_MED, 14), fill=hex_rgba(T["warn"]))
    d.text((cx0 + 18, wy + 106), "Saúde", font=font(F_MED, 13), fill=hex_rgba(T["text_muted"]))
    draw_bar(im, T, (cx0 + 74, wy + 108, mid_x - 16, wy + 120), 0.94, T["ok"])
    d.text((cx0 + 18, wy + 132), "Humor", font=font(F_MED, 13), fill=hex_rgba(T["text_muted"]))
    draw_bar(im, T, (cx0 + 74, wy + 134, mid_x - 16, wy + 146), 0.82, T["info"])
    draw_button(im, T, (mid_x - 150, wy + 152, mid_x - 16, wy + 178), "Abrir Ficha", "sec", 13)

    # Card 3 Esquerda: Benefício do próximo nível
    ny = wy + 198
    draw_card(im, T, (cx0, ny, mid_x, cy1 - 58))
    d.text((cx0 + 16, ny + 12), "BÔNUS DO NÍVEL 3", font=font(F_BOLD, 14), fill=hex_rgba(T["accent_bright"]))
    d.text((cx0 + 16, ny + 38), "• Velocidade de obra: +25%", font=font(F_MED, 15), fill=hex_rgba(T["text"]))
    d.text((cx0 + 16, ny + 62), "• Libera melhorias Nv. 3 nos demais prédios", font=font(F_MED, 15), fill=hex_rgba(T["text"]))
    d.text((cx0 + 16, ny + 86), "• Bancada coberta e prateleira de tábuas", font=font(F_MED, 15), fill=hex_rgba(T["text_sec"]))

    # Coluna Direita: Lista de Materiais para o Upgrade
    rx0 = mid_x + 16
    draw_card(im, T, (rx0, cy0, cx1, cy1 - 58))
    d.text((rx0 + 18, cy0 + 14), "MATERIAIS PARA MELHORIA (NÍVEL 3)", font=font(F_BOLD, 15), fill=hex_rgba(T["accent_bright"]))
    d.text((rx0 + 18, cy0 + 38), "Estoque verificado no Armazém Central e no inventário do construtor.", font=font(F_MED, 14), fill=hex_rgba(T["text_muted"]))

    mats = [
        ("wood", "Tábua de Carvalho", 64, 64, True),
        ("stone", "Tijolo de Pedra", 48, 48, True),
        ("slate", "Telha de Ardósia", 20, 32, False),
        ("glass", "Janela de Vidro", 2, 6, False),
        ("iron", "Reforço de Ferro", 8, 8, True),
        ("lantern", "Lanterna de Ferro", 4, 4, True),
    ]
    my = cy0 + 72
    for kind, mname, have, need, ok in mats:
        draw_card(im, T, (rx0 + 16, my, cx1 - 16, my + 68), hovered=(not ok))
        ic = make_pixel_icon(kind, 36)
        im.paste(ic, (rx0 + 28, my + 16), ic)
        d.text((rx0 + 78, my + 12), mname, font=font(F_BOLD, 16), fill=hex_rgba(T["text"]))
        draw_bar(im, T, (rx0 + 78, my + 40, cx1 - 190, my + 52), have / need, T["ok"] if ok else T["err"])
        col = T["ok"] if ok else T["err"]
        st = "OK (pronto)" if ok else f"Faltam {need - have}"
        d.text((cx1 - 175, my + 14), f"{have} / {need}", font=font(F_BOLD, 16), fill=hex_rgba(col))
        d.text((cx1 - 175, my + 38), st, font=font(F_SEMI, 14), fill=hex_rgba(col))
        my += 78

    # Dica de pedido automático
    d.text((rx0 + 18, cy1 - 92), "Os itens faltantes já estão na fila do Armazém (#Pedido 105).", font=font(F_MED, 14), fill=hex_rgba(T["info"]))

    # Rodapé
    by = cy1 - 44
    draw_button(im, T, (cx0, by, cx0 + 140, cy1), "< Prédios", "sec", 15)
    draw_button(im, T, (cx1 - 460, by, cx1 - 310, cy1), "Reparar", "sec", 15)
    draw_button(im, T, (cx1 - 298, by, cx1 - 154, cy1), "Pedir Itens", "pri", 15)
    draw_button(im, T, (cx1 - 142, by, cx1, cy1), "Melhorar", "gold", 15)
    im.save(out_path)

def render_armazem(out_path):
    T = THEMES["B"]
    im = get_game_backdrop()
    d = ImageDraw.Draw(im)
    win = (390, 145, 1530, 935)
    cx0, cy0, cx1, cy1 = draw_window(
        im, T, win,
        "ARMAZÉM CENTRAL — VALE VERDE",
        "Nível 3 · Capacidade: 1.480 / 2.000 itens (74%) · 1 entregador ativo",
        icon_img=load_marker("warehouse", 40),
    )
    tabs = ["Visão Geral", "Prédios (12)", "Colonos (14)", "Armazém", "Planta", "Bandeira", "Log"]
    y = draw_tabs(im, T, cx0, cy0, cx1, tabs, 3)

    # Barra de capacidade
    d.text((cx0, y + 2), "Capacidade ocupada:", font=font(F_SEMI, 15), fill=hex_rgba(T["text_sec"]))
    draw_bar(im, T, (cx0 + 165, y + 4, cx0 + 520, y + 22), 0.74, T["info"])
    d.text((cx0 + 534, y + 2), "74% (520 espaços livres)", font=font(F_BOLD, 15), fill=hex_rgba(T["info"]))
    y += 38

    # Split: Estoque à esquerda (60%), Pedidos pendentes à direita (40%)
    mid_x = cx0 + 640
    # Esquerda: Estoque
    draw_card(im, T, (cx0, y, mid_x, cy1 - 54))
    d.text((cx0 + 16, y + 12), "ESTOQUE DA COLÔNIA", font=font(F_BOLD, 15), fill=hex_rgba(T["accent_bright"]))
    fx = cx0 + 16
    fx = draw_chip(im, T, fx, y + 40, "Todos", active=True)
    fx = draw_chip(im, T, fx, y + 40, "Construção")
    fx = draw_chip(im, T, fx, y + 40, "Alimentos")
    fx = draw_chip(im, T, fx, y + 40, "Ferramentas")

    items = [
        ("wood", "Tábua de Carvalho", "342 un.", "Em alta", T["ok"]),
        ("stone", "Tijolo de Pedra", "218 un.", "Estável", T["ok"]),
        ("slate", "Telha de Ardósia", "20 un.", "Baixo!", T["err"]),
        ("glass", "Janela de Vidro", "2 un.", "Crítico!", T["err"]),
        ("wheat", "Trigo / Fardo Feno", "186 un.", "18 dias", T["ok"]),
        ("iron", "Lingote de Ferro", "44 un.", "Estável", T["info"]),
        ("lantern", "Lanterna de Ferro", "16 un.", "Estável", T["info"]),
        ("resource", "Caixote de Entrega", "28 un.", "Pronto", T["ok"]),
    ]
    iy = y + 86
    cw = (mid_x - cx0 - 44) // 2
    for idx, (kind, name, qty, st, col) in enumerate(items):
        col_i = idx % 2
        row_i = idx // 2
        ix0 = cx0 + 16 + col_i * (cw + 12)
        iy0 = iy + row_i * 78
        draw_card(im, T, (ix0, iy0, ix0 + cw, iy0 + 68))
        ic = make_pixel_icon(kind, 34)
        im.paste(ic, (ix0 + 12, iy0 + 17), ic)
        d.text((ix0 + 56, iy0 + 11), name, font=font(F_BOLD, 15), fill=hex_rgba(T["text"]))
        d.text((ix0 + 56, iy0 + 36), qty, font=font(F_BOLD, 16), fill=hex_rgba(T["accent_bright"]))
        draw_badge(im, T, ix0 + cw - 86, iy0 + 34, st, col)

    # Direita: Pedidos Pendentes
    rx0 = mid_x + 16
    draw_card(im, T, (rx0, y, cx1, cy1 - 54))
    d.text((rx0 + 16, y + 12), "PEDIDOS PENDENTES (3)", font=font(F_BOLD, 15), fill=hex_rgba(T["warn"]))
    reqs = [
        ("URGENTE", T["err"], "Cabana do Construtor #1", "12× Telha de Ardósia, 4× Vidro", "Falta no estoque"),
        ("ALTA", T["warn"], "Forja do Ferreiro", "16× Lingote de Ferro", "Entregador Téo a caminho"),
        ("NORMAL", T["info"], "Fazenda Sul", "8× Semente de Trigo", "Na fila (próxima viagem)"),
    ]
    qy = y + 46
    for prio, col, who, what, st in reqs:
        draw_card(im, T, (rx0 + 14, qy, cx1 - 14, qy + 116))
        draw_badge(im, T, rx0 + 26, qy + 12, prio, col)
        d.text((rx0 + 116, qy + 14), who, font=font(F_BOLD, 15), fill=hex_rgba(T["text"]))
        d.text((rx0 + 26, qy + 44), what, font=font(F_SEMI, 15), fill=hex_rgba(T["accent_bright"]))
        d.text((rx0 + 26, qy + 70), st, font=font(F_MED, 13), fill=hex_rgba(T["text_sec"]))
        draw_button(im, T, (cx1 - 134, qy + 74, cx1 - 24, qy + 104), "Atender", "pri", 13)
        qy += 126

    by = cy1 - 42
    draw_button(im, T, (cx0, by, cx0 + 220, cy1), "Depositar do Inventário", "gold", 15)
    draw_button(im, T, (cx0 + 234, by, cx0 + 414, cy1), "Organizar Baús", "sec", 15)
    draw_button(im, T, (cx1 - 150, by, cx1, cy1), "Atualizar", "sec", 15)
    im.save(out_path)

def render_colonos(out_path):
    T = THEMES["B"]
    im = get_game_backdrop()
    d = ImageDraw.Draw(im)
    win = (390, 145, 1530, 935)
    cx0, cy0, cx1, cy1 = draw_window(
        im, T, win,
        "COLONOS — VALE VERDE",
        "14 moradores ativos · 18 vagas de moradia · 12 trabalhadores alocados",
        icon_img=make_pixel_icon("colonist", 40),
    )
    tabs = ["Visão Geral", "Prédios (12)", "Colonos (14)", "Armazém", "Planta", "Bandeira", "Log"]
    y = draw_tabs(im, T, cx0, cy0, cx1, tabs, 2)

    # Split: Lista à esquerda (45%), Ficha à direita (55%)
    mid_x = cx0 + 470
    # Esquerda: lista de colonos
    cols = [
        ("Breno", "Construtor", "#E0A030", 0.94, "Aguardando ardósia", True),
        ("Clara", "Construtora", "#E0A030", 0.98, "Melhorando Armazém", False),
        ("Lia", "Fazendeira", "#7FAF3A", 0.91, "Colhendo trigo", False),
        ("Dário", "Lenhador", "#B5432E", 0.86, "Cortando carvalho", False),
        ("Téo", "Entregador", "#C98A4B", 0.95, "Levando ferro à Forja", False),
        ("Mateus", "Guarda", "#3E5F9E", 0.88, "Patrulhando Portão N", False),
        ("Nina", "Moradora", "#E6D6B0", 1.00, "Disponível p/ cargo", False),
    ]
    ry = y
    for name, role, rcol, hp, task, sel in cols:
        draw_card(im, T, (cx0, ry, mid_x, ry + 68), hovered=sel)
        # Tarja lateral com a cor da profissão (STYLE_GUIDE §9)
        d.rectangle([cx0 + 2, ry + 2, cx0 + 10, ry + 66], fill=hex_rgba(rcol))
        ic = make_pixel_icon("colonist", 34)
        im.paste(ic, (cx0 + 22, ry + 17), ic)
        d.text((cx0 + 66, ry + 10), name, font=font(F_BOLD, 16), fill=hex_rgba(T["text"]))
        draw_badge(im, T, cx0 + 150, ry + 10, role, rcol)
        d.text((cx0 + 66, ry + 38), task, font=font(F_MED, 14), fill=hex_rgba(T["text_sec"]))
        draw_bar(im, T, (mid_x - 84, ry + 42, mid_x - 14, ry + 52), hp, T["ok"])
        ry += 74

    # Direita: Ficha do colono selecionado (Breno)
    rx0 = mid_x + 16
    draw_card(im, T, (rx0, y, cx1, cy1 - 52))
    # Cabeçalho da ficha
    d.rectangle([rx0 + 2, y + 2, cx1 - 2, y + 92], fill=hex_rgba(T["header_bg"]))
    d.line([(rx0 + 2, y + 92), (cx1 - 2, y + 92)], fill=hex_rgba(T["accent"]), width=2)
    # Avatar grande pixel-art
    av = make_pixel_icon("colonist", 64)
    im.paste(av, (rx0 + 20, y + 14), av)
    d.text((rx0 + 98, y + 16), "BRENO", font=font(F_TITLE, 22), fill=hex_rgba(T["accent_bright"]))
    draw_badge(im, T, rx0 + 200, y + 18, "CONSTRUTOR · NV. 4", "#E0A030")
    d.text((rx0 + 98, y + 52), "Trabalho: Cabana do Construtor #1 · Casa: Casa em L #1", font=font(F_MED, 14), fill=hex_rgba(T["text_sec"]))

    # Sub-abas da ficha (Geral / Habilidades / Trabalho)
    sy = draw_tabs(im, T, rx0 + 16, y + 104, cx1 - 16, ["Geral", "Habilidades", "Trabalho"], 1)

    # Barras de estado vital
    d.text((rx0 + 20, sy), "Saúde (94%)", font=font(F_SEMI, 14), fill=hex_rgba(T["text"]))
    draw_bar(im, T, (rx0 + 130, sy + 2, rx0 + 300, sy + 16), 0.94, T["ok"])
    d.text((rx0 + 320, sy), "Humor (82%)", font=font(F_SEMI, 14), fill=hex_rgba(T["text"]))
    draw_bar(im, T, (rx0 + 426, sy + 2, cx1 - 20, sy + 16), 0.82, T["info"])

    # Habilidades (6 atributos)
    sy += 36
    d.text((rx0 + 20, sy), "ATRIBUTOS E HABILIDADES", font=font(F_BOLD, 14), fill=hex_rgba(T["text_muted"]))
    sy += 28
    skills = [
        ("Construção", 14, 20, "#E0A030"),
        ("Força", 11, 20, T["ok"]),
        ("Destreza", 12, 20, T["info"]),
        ("Resistência", 13, 20, T["ok"]),
        ("Inteligência", 9, 20, T["accent_bright"]),
        ("Carisma", 7, 20, "#B884D9"),
    ]
    for sname, sval, smax, scol in skills:
        d.text((rx0 + 20, sy), sname, font=font(F_SEMI, 15), fill=hex_rgba(T["text"]))
        draw_bar(im, T, (rx0 + 150, sy + 3, cx1 - 88, sy + 17), sval / smax, scol)
        d.text((cx1 - 74, sy), f"{sval}/{smax}", font=font(F_BOLD, 15), fill=hex_rgba(scol))
        sy += 34

    # Ações do colono
    draw_button(im, T, (rx0 + 20, cy1 - 104, rx0 + 210, cy1 - 66), "Trocar Profissão", "sec", 14)
    draw_button(im, T, (rx0 + 224, cy1 - 104, rx0 + 414, cy1 - 66), "Localizar no Mapa", "pri", 14)
    draw_button(im, T, (cx1 - 160, cy1 - 104, cx1 - 20, cy1 - 66), "Curar / Alimentar", "gold", 14)

    by = cy1 - 40
    draw_button(im, T, (cx0, by, cx0 + 180, cy1), "Recrutar Colono", "gold", 15)
    draw_button(im, T, (cx1 - 140, by, cx1, cy1), "Atualizar", "sec", 15)
    im.save(out_path)

def render_editor_bandeira(out_path):
    T = THEMES["B"]
    im = get_game_backdrop()
    d = ImageDraw.Draw(im)
    win = (380, 140, 1540, 940)
    cx0, cy0, cx1, cy1 = draw_window(
        im, T, win,
        "BANDEIRA DA COLÔNIA — VALE VERDE",
        "Personalize o estandarte da Prefeitura, postos de guarda e ícone no mapa",
        icon_img=make_pixel_icon("flag", 40),
    )
    tabs = ["Visão Geral", "Prédios (12)", "Colonos (14)", "Armazém", "Planta", "Bandeira", "Log"]
    y = draw_tabs(im, T, cx0, cy0, cx1, tabs, 5)

    # Esquerda: 12 padrões reais + paleta de cores (62%) | Direita: Prévia do estandarte + escudo (38%)
    mid_x = cx0 + 680

    # Grade de 12 padrões reais de /workspace/hycolonies/docs/art/flags/masks_32
    draw_card(im, T, (cx0, y, mid_x, y + 266))
    d.text((cx0 + 16, y + 12), "1. ESCOLHA O PADRÃO DO EMBLEMA (12 PADRÕES)", font=font(F_BOLD, 15), fill=hex_rgba(T["accent_bright"]))
    emblems = [
        ("tree", "Árvore"), ("tower", "Torre"), ("wheat", "Trigo"), ("star", "Estrela"),
        ("sun", "Sol"), ("diamond", "Losango"), ("chevron", "Divisa"), ("cross", "Cruz"),
        ("saltire", "Aspa"), ("stripes_v", "Verticais"), ("stripes_h", "Horizontais"), ("border", "Moldura"),
    ]
    sel_emb = "tree"
    pri_col = "#3E6B4F"
    sec_col = "#F5D07A"
    for idx, (eid, ename) in enumerate(emblems):
        ci = idx % 6
        ri = idx // 6
        ex0 = cx0 + 18 + ci * 108
        ey0 = y + 46 + ri * 106
        is_sel = (eid == sel_emb)
        draw_card(im, T, (ex0, ey0, ex0 + 98, ey0 + 96), hovered=is_sel)
        emb_img = render_emblem_banner(eid, pri_col, sec_col, size=56, banner_shape=False)
        im.paste(emb_img, (ex0 + 21, ey0 + 8), emb_img)
        f_e = font(F_BOLD if is_sel else F_MED, 13)
        tw = d.textlength(ename, font=f_e)
        d.text((ex0 + (98 - tw)//2, ey0 + 70), ename, font=f_e, fill=hex_rgba(T["accent_bright"] if is_sel else T["text_sec"]))

    # Seletor de cores (Primária e Secundária)
    cy_pal = y + 280
    draw_card(im, T, (cx0, cy_pal, mid_x, cy1 - 54))
    palette = [
        "#3E6B4F", "#9C4332", "#3E5F9E", "#6B4527", "#2B333D", "#8E4A8E",
        "#F5D07A", "#E6D6B0", "#8A9A3E", "#2F8C8A", "#FF7A1C", "#F2F5F9",
    ]
    d.text((cx0 + 16, cy_pal + 14), "2. COR PRIMÁRIA (FUNDO DO PANO)", font=font(F_BOLD, 14), fill=hex_rgba(T["text"]))
    for i, c in enumerate(palette):
        sx = cx0 + 16 + i * 54
        sy = cy_pal + 42
        d.rectangle([sx, sy, sx + 44, sy + 44], fill=hex_rgba(c), outline=hex_rgba("#FFFFFF" if c == pri_col else T["border_out"]), width=3 if c == pri_col else 2)
        if c == pri_col:
            d.rectangle([sx-3, sy-3, sx+47, sy+47], outline=hex_rgba(T["accent_bright"]), width=2)

    d.text((cx0 + 16, cy_pal + 104), "3. COR SECUNDÁRIA (EMBLEMA)", font=font(F_BOLD, 14), fill=hex_rgba(T["text"]))
    for i, c in enumerate(palette):
        sx = cx0 + 16 + i * 54
        sy = cy_pal + 132
        d.rectangle([sx, sy, sx + 44, sy + 44], fill=hex_rgba(c), outline=hex_rgba("#FFFFFF" if c == sec_col else T["border_out"]), width=3 if c == sec_col else 2)
        if c == sec_col:
            d.rectangle([sx-3, sy-3, sx+47, sy+47], outline=hex_rgba(T["accent_bright"]), width=2)

    d.text((cx0 + 16, cy_pal + 190), "Cores aplicadas automaticamente nos estandartes da Prefeitura, Guardas e nomes dos colonos.", font=font(F_MED, 13), fill=hex_rgba(T["text_muted"]))

    # Direita: Prévia do Estandarte + Escudo/Mapa
    rx0 = mid_x + 16
    draw_card(im, T, (rx0, y, cx1, cy1 - 54))
    d.text((rx0 + 18, y + 12), "PRÉVIA EM TEMPO REAL", font=font(F_BOLD, 15), fill=hex_rgba(T["accent_bright"]))
    big_banner = render_emblem_banner(sel_emb, pri_col, sec_col, size=184, banner_shape=True)
    im.paste(big_banner, (rx0 + (cx1 - rx0 - big_banner.width)//2, y + 48), big_banner)

    # Mini prévia: Escudo do mapa + Nome do colono
    py = y + 360
    d.line([(rx0 + 18, py), (cx1 - 18, py)], fill=hex_rgba(T["card_border"]), width=2)
    d.text((rx0 + 18, py + 12), "NO MAPA E NOS COLONOS", font=font(F_BOLD, 13), fill=hex_rgba(T["text_muted"]))
    mini = render_emblem_banner(sel_emb, pri_col, sec_col, size=48, banner_shape=False)
    im.paste(mini, (rx0 + 22, py + 42), mini)
    d.text((rx0 + 84, py + 44), "[Vale Verde] Breno", font=font(F_BOLD, 17), fill=hex_rgba(sec_col))
    d.text((rx0 + 84, py + 68), "Cor do nome no jogo + ícone", font=font(F_MED, 13), fill=hex_rgba(T["text_sec"]))
    d.text((rx0 + 22, py + 106), "Padrão: Árvore · #3E6B4F + #F5D07A", font=font(F_MONO, 13), fill=hex_rgba(T["text_muted"]))

    # Rodapé
    by = cy1 - 42
    draw_button(im, T, (cx0, by, cx0 + 150, cy1), "Aleatório", "sec", 15)
    draw_button(im, T, (cx0 + 162, by, cx0 + 302, cy1), "Restaurar", "sec", 15)
    draw_button(im, T, (cx1 - 210, by, cx1, cy1), "Salvar Bandeira", "gold", 16)
    im.save(out_path)

def render_planta_cidade(out_path):
    T = THEMES["B"]
    im = get_game_backdrop()
    d = ImageDraw.Draw(im)
    win = (380, 140, 1540, 940)
    cx0, cy0, cx1, cy1 = draw_window(
        im, T, win,
        "PLANTA DA CIDADE — VALE VERDE",
        "Raio da colônia: 64 blocos · Clique num marcador para focar ou teletransportar",
        icon_img=load_marker("colony_center", 40),
    )
    tabs = ["Visão Geral", "Prédios (12)", "Colonos (14)", "Armazém", "Planta", "Bandeira", "Log"]
    y = draw_tabs(im, T, cx0, cy0, cx1, tabs, 4)

    # Mapa à esquerda (70%), Legenda à direita (30%)
    mid_x = cx0 + 750
    draw_card(im, T, (cx0, y, mid_x, cy1 - 52))
    mx0, my0, mx1, my1 = cx0 + 10, y + 10, mid_x - 10, cy1 - 62

    # Desenhar terreno top-down pixel-art (grade limpa)
    d.rectangle([mx0, my0, mx1, my1], fill=(54, 78, 44, 255), outline=hex_rgba(T["border_out"]), width=2)
    # Rio azulado no canto esquerdo-inferior
    d.polygon([(mx0+2, my0+340), (mx0+160, my0+370), (mx0+280, my1-2), (mx0+2, my1-2)], fill=(48, 86, 118, 255))
    d.polygon([(mx0+2, my0+358), (mx0+150, my0+386), (mx0+255, my1-2), (mx0+2, my1-2)], fill=(60, 104, 138, 255))
    # Bosques
    for bx, by_t, br in [(mx0+60, my0+60, 38), (mx0+620, my0+70, 44), (mx0+640, my0+390, 40)]:
        d.rectangle([bx-br, by_t-br, bx+br, by_t+br], fill=(42, 64, 34, 255))
    # Grade sutil de chunks
    for gx in range(mx0 + 64, mx1, 64):
        d.line([(gx, my0), (gx, my1)], fill=(255, 255, 255, 22), width=1)
    for gy in range(my0 + 64, my1, 64):
        d.line([(mx0, gy), (mx1, gy)], fill=(255, 255, 255, 22), width=1)

    # Fronteira da colônia (tracejado dourado)
    fx0, fy0, fx1, fy1 = mx0 + 95, my0 + 42, mx1 - 95, my1 - 42
    d.rectangle([fx0, fy0, fx1, fy1], outline=hex_rgba(T["accent_bright"], 200), width=3)

    # Estradas da vila
    cx_m, cy_m = (mx0 + mx1) // 2, (my0 + my1) // 2
    d.rectangle([cx_m - 12, fy0 + 20, cx_m + 12, fy1 - 20], fill=(124, 96, 64, 255))
    d.rectangle([fx0 + 30, cy_m - 12, fx1 - 30, cy_m + 12], fill=(124, 96, 64, 255))

    # Pegadas e marcadores reais de /workspace/hycolonies/docs/art/flags/markers_32
    spots = [
        ("town_hall", "Prefeitura", cx_m, cy_m, 52, "#9C4332"),
        ("warehouse", "Armazém", cx_m + 110, cy_m - 75, 44, "#4A5A6E"),
        ("builder_hut", "Construtor", cx_m - 115, cy_m - 70, 38, "#C8962E"),
        ("farm", "Fazenda Sul", cx_m + 115, cy_m + 95, 50, "#6E8E36"),
        ("lumberjack", "Lenhador", cx_m - 150, cy_m + 80, 42, "#7A4F2B"),
        ("courier_hut", "Entregador", cx_m + 185, cy_m, 36, "#B5783A"),
        ("house", "Casa #1", cx_m - 110, cy_m, 34, "#8E5A38"),
        ("house", "Casa #2", cx_m - 185, cy_m - 10, 34, "#8E5A38"),
        ("guard_post", "Guarda N", cx_m, fy0 + 32, 32, "#3E5F9E"),
    ]
    for mid, lbl, sx, sy, sz, pcol in spots:
        d.rectangle([sx - sz//2, sy - sz//2, sx + sz//2, sy + sz//2], fill=hex_rgba(pcol, 210), outline=(20, 14, 10, 255), width=2)
        mk = load_marker(mid, 32)
        im.paste(mk, (sx - 16, sy - 16), mk)
        f_m = font(F_BOLD, 12)
        tw = d.textlength(lbl, font=f_m)
        d.rectangle([sx - tw//2 - 4, sy + sz//2 + 2, sx + tw//2 + 4, sy + sz//2 + 18], fill=(15, 20, 28, 210))
        d.text((sx - tw//2, sy + sz//2 + 3), lbl, font=f_m, fill=hex_rgba(T["text"]))

    # Rosa dos ventos
    d.rectangle([mx1 - 54, my0 + 12, mx1 - 12, my0 + 54], fill=(15, 20, 28, 210), outline=hex_rgba(T["accent"]), width=2)
    d.text((mx1 - 39, my0 + 16), "N", font=font(F_BOLD, 18), fill=hex_rgba(T["accent_bright"]))
    d.polygon([(mx1 - 33, my0 + 36), (mx1 - 40, my0 + 48), (mx1 - 26, my0 + 48)], fill=hex_rgba(T["accent_bright"]))

    # Legenda lateral direita
    rx0 = mid_x + 16
    draw_card(im, T, (rx0, y, cx1, cy1 - 52))
    d.text((rx0 + 16, y + 14), "LEGENDA DOS PRÉDIOS", font=font(F_BOLD, 15), fill=hex_rgba(T["accent_bright"]))
    leg = [
        ("town_hall", "Prefeitura", "1"),
        ("house", "Casas / Moradias", "4"),
        ("builder_hut", "Cabana do Construtor", "1"),
        ("warehouse", "Armazém Central", "1"),
        ("farm", "Fazendas", "1"),
        ("lumberjack", "Acamp. Lenhador", "1"),
        ("courier_hut", "Posto do Entregador", "1"),
        ("guard_post", "Postos de Guarda", "2"),
    ]
    ly = y + 48
    for mid, lname, cnt in leg:
        mk = load_marker(mid, 28)
        im.paste(mk, (rx0 + 16, ly), mk)
        d.text((rx0 + 54, ly + 5), lname, font=font(F_SEMI, 15), fill=hex_rgba(T["text"]))
        d.text((cx1 - 36, ly + 5), cnt, font=font(F_BOLD, 15), fill=hex_rgba(T["accent_bright"]))
        ly += 40

    # Seleção ativa na legenda
    sy = ly + 16
    draw_card(im, T, (rx0 + 12, sy, cx1 - 12, cy1 - 66), hovered=True)
    d.text((rx0 + 24, sy + 10), "SELECIONADO: PREFEITURA", font=font(F_BOLD, 14), fill=hex_rgba(T["accent_bright"]))
    d.text((rx0 + 24, sy + 34), "Nível 3 · X: 120, Y: 64, Z: -44", font=font(F_MED, 14), fill=hex_rgba(T["text_sec"]))
    draw_button(im, T, (rx0 + 24, sy + 64, rx0 + 164, sy + 96), "Teletransportar", "pri", 14)
    draw_button(im, T, (rx0 + 174, sy + 64, cx1 - 24, sy + 96), "Inspecionar", "sec", 14)

    # Rodapé
    by = cy1 - 40
    draw_button(im, T, (cx0, by, cx0 + 110, cy1), "Zoom +", "sec", 14)
    draw_button(im, T, (cx0 + 120, by, cx0 + 230, cy1), "Zoom -", "sec", 14)
    draw_button(im, T, (cx0 + 240, by, cx0 + 410, cy1), "Centralizar Vila", "sec", 14)
    draw_button(im, T, (cx1 - 200, by, cx1, cy1), "Modo Visão Aérea", "gold", 15)
    im.save(out_path)

def render_menu_city_cane(out_path):
    T = THEMES["B"]
    im = get_game_backdrop()
    d = ImageDraw.Draw(im)

    # Popup compacto central + barra lateral de posicionamento (como o Placement real do mod!)
    win = (660, 185, 1260, 885)
    cx0, cy0, cx1, cy1 = draw_window(
        im, T, win,
        "MENU DO CITY CANE",
        "Tier 1 · Emerald Wilds (Esmeralda) · Colônia: Vale Verde",
        icon_img=make_pixel_icon("cane", 40),
    )

    # Info da City Cane no topo
    draw_card(im, T, (cx0, cy0, cx1, cy0 + 68))
    ic_c = make_pixel_icon("cane", 40)
    im.paste(ic_c, (cx0 + 14, cy0 + 14), ic_c)
    d.text((cx0 + 66, cy0 + 12), "City Cane T1 — Esmeralda", font=font(F_BOLD, 16), fill=hex_rgba("#3FBF6A"))
    d.text((cx0 + 66, cy0 + 36), "Alcance: 64 blocos · Estilo ativo: Medieval / Madeira", font=font(F_MED, 14), fill=hex_rgba(T["text_sec"]))

    # Grade 2x4 de ações rápidas
    actions = [
        ("town_hall", "Prefeitura", "Resumo e KPIs", "gold"),
        ("builder_hut", "Construir Prédio", "Escolher blueprint", "pri"),
        ("colony_center", "Visão Aérea", "Posicionar do alto", "pri"),
        ("warehouse", "Armazém", "Estoque e pedidos", "sec"),
        ("colonist_px", "Colonos", "14 ativos / 18 vagas", "sec"),
        ("flag_px", "Bandeira", "Emblema e cores", "sec"),
        ("farm", "Planta da Cidade", "Mapa com legenda", "sec"),
        ("alert_px", "Log de Eventos", "2 alertas novos", "sec"),
    ]
    ay = cy0 + 82
    cw = (cx1 - cx0 - 12) // 2
    for idx, (ic_id, title_a, sub_a, v) in enumerate(actions):
        ci = idx % 2
        ri = idx // 2
        ax0 = cx0 + ci * (cw + 12)
        ay0 = ay + ri * 88
        draw_card(im, T, (ax0, ay0, ax0 + cw, ay0 + 78), hovered=(idx < 2))
        if ic_id.endswith("_px"):
            ic = make_pixel_icon(ic_id.replace("_px", ""), 38)
        else:
            ic = load_marker(ic_id, 38)
        im.paste(ic, (ax0 + 14, ay0 + 20), ic)
        d.text((ax0 + 64, ay0 + 16), title_a, font=font(F_BOLD, 17), fill=hex_rgba(T["accent_bright"] if idx == 0 else T["text"]))
        d.text((ax0 + 64, ay0 + 42), sub_a, font=font(F_MED, 14), fill=hex_rgba(T["text_sec"]))

    # Ação de fundação / estilo no rodapé
    by = cy1 - 94
    draw_card(im, T, (cx0, by, cx1, cy1 - 48))
    d.text((cx0 + 14, by + 12), "Atalho: Clique direito = Abrir Menu · Shift + Direito = Visão Aérea", font=font(F_MED, 14), fill=hex_rgba(T["text_muted"]))

    draw_button(im, T, (cx0, cy1 - 40, cx0 + 250, cy1), "Fundar Nova Colônia Aqui", "gold", 15)
    draw_button(im, T, (cx1 - 150, cy1 - 40, cx1, cy1), "Fechar", "sec", 15)

    # Painel lateral de colocação (preview do HyColoniesPlacement.ui reestilizado!)
    pwin = (40, 220, 380, 740)
    px0, py0, px1, py1 = draw_window(im, T, pwin, "ÂNCORA", "Casa em L · Nv. 1", icon_img=load_marker("house", 36))
    draw_badge(im, T, px0, py0, "LOCAL VÁLIDO", T["ok"])
    d.text((px0, py0 + 36), "Posição: X 148, Y 64, Z -18", font=font(F_MED, 14), fill=hex_rgba(T["text_sec"]))
    d.text((px0, py0 + 58), "Rotação: 90° · Passo: 1 bloco", font=font(F_MED, 14), fill=hex_rgba(T["text_muted"]))
    draw_button(im, T, (px0 + 75, py0 + 96, px1 - 75, py0 + 132), "Norte (N)", "sec", 14)
    draw_button(im, T, (px0, py0 + 140, px0 + 136, py0 + 176), "< Oeste", "sec", 14)
    draw_button(im, T, (px1 - 136, py0 + 140, px1, py0 + 176), "Leste ->", "sec", 14)
    draw_button(im, T, (px0 + 75, py0 + 184, px1 - 75, py0 + 220), "Sul (S)", "sec", 14)
    draw_button(im, T, (px0, py0 + 240, px0 + 136, py0 + 276), "Passo: 1", "sec", 14)
    draw_button(im, T, (px1 - 136, py0 + 240, px1, py0 + 276), "Girar 90°", "sec", 14)
    draw_button(im, T, (px0, py1 - 42, px0 + 136, py1), "Confirmar", "pri", 15)
    draw_button(im, T, (px1 - 136, py1 - 42, px1, py1), "Cancelar", "danger", 15)

    im.save(out_path)

def render_comparativo(out_path):
    """Monta a folha comparativa das 3 direções lado a lado (Prefeitura + Log + Paleta)."""
    cw, ch = 2160, 1460
    sheet = Image.new("RGBA", (cw, ch), (14, 18, 26, 255))
    d = ImageDraw.Draw(sheet)

    # Título geral
    d.text((48, 28), "HYCOLONIES — COMPARATIVO DE 3 DIREÇÕES DE UI", font=font(F_TITLE, 34), fill=(245, 208, 122, 255))
    d.text((48, 72), "Todas as telas são popups sobre o jogo escurecido · Mesmo layout base, 3 identidades visuais coerentes com o STYLE_GUIDE.md", font=font(F_MED, 18), fill=(176, 192, 210, 255))

    cols = [
        ("A", "dirA_01_prefeitura.png", "dirA_06_log_eventos.png", "Forte clima de livro/pergaminho medieval; mais clara à noite.", False),
        ("B", "dirB_01_prefeitura.png", "dirB_06_log_eventos.png", "Encaixa no Hytale vanilla, melhor contraste em listas e vale para os 5 estilos.", True),
        ("C", "dirC_01_prefeitura.png", "dirC_06_log_eventos.png", "Muito charme Kweebec; mais ligada ao bioma de floresta.", False),
    ]
    col_w = 676
    gap = 24
    for idx, (tk, f_pref, f_log, note, rec) in enumerate(cols):
        T = THEMES[tk]
        x0 = 42 + idx * (col_w + gap)
        y0 = 114
        bd_col = (245, 208, 122, 255) if rec else (58, 72, 94, 255)
        d.rectangle([x0, y0, x0 + col_w, ch - 36], fill=(22, 28, 38, 255), outline=bd_col, width=4 if rec else 2)

        # Cabeçalho da coluna
        d.text((x0 + 18, y0 + 16), T["name"], font=font(F_BOLD, 24), fill=(245, 208, 122, 255) if rec else (240, 244, 248, 255))
        d.text((x0 + 18, y0 + 48), T["tagline"], font=font(F_MED, 16), fill=(168, 184, 204, 255))
        if rec:
            d.rectangle([x0 + col_w - 178, y0 + 14, x0 + col_w - 16, y0 + 48], fill=(62, 107, 79, 255), outline=(245, 208, 122, 255), width=2)
            d.text((x0 + col_w - 164, y0 + 21), "RECOMENDADA", font=font(F_BOLD, 16), fill=(255, 248, 230, 255))

        # Swatches de paleta
        swatches = [T["frame_mid"], T["bg"], T["card"], T["accent_bright"], T["btn_pri"], T["btn_gold"], T["text"]]
        for si, sc in enumerate(swatches):
            sx = x0 + 18 + si * 42
            d.rectangle([sx, y0 + 82, sx + 34, y0 + 112], fill=hex_rgba(sc), outline=(10, 12, 16, 255), width=2)

        # Crop focado do popup de Prefeitura + Log (recortando o popup 410..1510, 130..950)
        p_im = Image.open(os.path.join(OUT_DIR, f_pref)).crop((400, 125, 1520, 955))
        l_im = Image.open(os.path.join(OUT_DIR, f_log)).crop((400, 125, 1520, 955))
        pw = col_w - 36
        ph = int(pw * p_im.height / p_im.width)
        p_im = p_im.resize((pw, ph), Image.LANCZOS)
        l_im = l_im.resize((pw, ph), Image.LANCZOS)

        d.text((x0 + 18, y0 + 124), "Prefeitura (Visão Geral)", font=font(F_SEMI, 15), fill=(190, 204, 220, 255))
        sheet.paste(p_im, (x0 + 18, y0 + 148))
        d.rectangle([x0 + 18, y0 + 148, x0 + 18 + pw, y0 + 148 + ph], outline=(70, 84, 106, 255), width=2)

        ly = y0 + 148 + ph + 18
        d.text((x0 + 18, ly), "Log de Eventos", font=font(F_SEMI, 15), fill=(190, 204, 220, 255))
        sheet.paste(l_im, (x0 + 18, ly + 24))
        d.rectangle([x0 + 18, ly + 24, x0 + 18 + pw, ly + 24 + ph], outline=(70, 84, 106, 255), width=2)

        # Nota resumida no rodapé da coluna
        ny = ly + 24 + ph + 16
        d.text((x0 + 18, ny), note, font=font(F_SEMI, 15), fill=(245, 208, 122, 255) if rec else (196, 208, 222, 255))

    sheet.save(out_path)

if __name__ == "__main__":
    # Direção B (recomendada) — todas as 9 telas
    render_prefeitura("B", os.path.join(OUT_DIR, "dirB_01_prefeitura.png"))
    render_lista_predios(os.path.join(OUT_DIR, "dirB_02_lista_predios.png"))
    render_inspetor_predio(os.path.join(OUT_DIR, "dirB_03_inspetor_predio.png"))
    render_armazem(os.path.join(OUT_DIR, "dirB_04_armazem.png"))
    render_colonos(os.path.join(OUT_DIR, "dirB_05_colonos.png"))
    render_log_eventos("B", os.path.join(OUT_DIR, "dirB_06_log_eventos.png"))
    render_editor_bandeira(os.path.join(OUT_DIR, "dirB_07_editor_bandeira.png"))
    render_planta_cidade(os.path.join(OUT_DIR, "dirB_08_planta_cidade.png"))
    render_menu_city_cane(os.path.join(OUT_DIR, "dirB_09_menu_city_cane.png"))

    # Direção A e Direção C — Prefeitura + Log de Eventos
    render_prefeitura("A", os.path.join(OUT_DIR, "dirA_01_prefeitura.png"))
    render_log_eventos("A", os.path.join(OUT_DIR, "dirA_06_log_eventos.png"))
    render_prefeitura("C", os.path.join(OUT_DIR, "dirC_01_prefeitura.png"))
    render_log_eventos("C", os.path.join(OUT_DIR, "dirC_06_log_eventos.png"))

    # Comparativo lado a lado
    render_comparativo(os.path.join(OUT_DIR, "comparativo_direcoes.png"))
    print("OK: 14 mockups gerados em", OUT_DIR)
