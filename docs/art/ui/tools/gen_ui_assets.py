#!/usr/bin/env python3
"""
Gera todos os assets finais de UI da Direcao B (Hytale Nativo Dourado) em:
  /workspace/hycolonies/src/main/resources/Common/UI/Custom/HyColonies/
- Texturas 9-slice com bordas coerentes ao Border declarado e miolo 100% uniforme
- Ornamentos, botoes (4 variantes x 4 estados), abas, chips, input, barra, tooltip, separador, scrollbar
- Icones pixel art nitidos em 32x32 e 64x64 (escala inteira NEAREST, alpha estritamente 0 ou 255)
- Copia dos marcadores (markers_32) e mascaras de bandeira (masks_64)
"""
import os
import shutil
from PIL import Image

OUT = "/workspace/hycolonies/src/main/resources/Common/UI/Custom/HyColonies"
ICONS_32 = os.path.join(OUT, "Icons")
ICONS_64 = os.path.join(OUT, "Icons64")
MARKERS_OUT = os.path.join(OUT, "Markers")
FLAGS_OUT = os.path.join(OUT, "Flags")
FLAGS_SRC = "/workspace/hycolonies/docs/art/flags"

for d in (OUT, ICONS_32, ICONS_64, MARKERS_OUT, FLAGS_OUT):
    os.makedirs(d, exist_ok=True)

def rgba(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)

T = (0, 0, 0, 0)

# Paleta Direcao B — Hytale Nativo Dourado
C = {
    "out": rgba("#0B0F15"),
    "frame_dark": rgba("#1D2532"),
    "frame_mid": rgba("#2D384B"),
    "frame_hi": rgba("#44546E"),
    "gold_lo": rgba("#6E4D16"),
    "gold_mid": rgba("#B88B3B"),
    "gold_hi": rgba("#D4A84F"),
    "gold_bright": rgba("#F5D07A"),
    "gold_spec": rgba("#FFE39C"),
    "bg": rgba("#171D26"),
    "bg_deep": rgba("#11161E"),
    "header_bg": rgba("#1E2634"),
    "header_hi": rgba("#2A3547"),
    "header_lo": rgba("#171E2A"),
    "card": rgba("#212A38"),
    "card_hi": rgba("#2A3547"),
    "card_border": rgba("#36455B"),
    "tab_bg": rgba("#1A212C"),
    "tab_border": rgba("#2D384B"),
    "tab_hover": rgba("#222C3B"),
    "tab_act": rgba("#273244"),
    "input_bg": rgba("#11161E"),
    "input_border": rgba("#3B4B63"),
    "bar_track": rgba("#121720"),
    "tooltip_bg": rgba("#0E131B"),
    # Botoes
    "pri_lo": rgba("#274734"), "pri": rgba("#3E6B4F"), "pri_hi": rgba("#558C69"), "pri_hov": rgba("#4B7F5E"), "pri_hov_hi": rgba("#73B088"), "pri_prs": rgba("#30553E"),
    "gld_lo": rgba("#6E4D16"), "gld": rgba("#A67828"), "gld_hi": rgba("#D4A84F"), "gld_hov": rgba("#BC8A32"), "gld_hov_hi": rgba("#FFE39C"), "gld_prs": rgba("#855E1C"),
    "sec_lo": rgba("#1D2532"), "sec": rgba("#2E3A4D"), "sec_hi": rgba("#41516B"), "sec_hov": rgba("#394860"), "sec_hov_hi": rgba("#5A6F91"), "sec_prs": rgba("#232C3B"),
    "dng_lo": rgba("#66291E"), "dng": rgba("#9C4332"), "dng_hi": rgba("#C25944"), "dng_hov": rgba("#B24E3B"), "dng_hov_hi": rgba("#E07B68"), "dng_prs": rgba("#7A3224"),
    "dis_lo": rgba("#181D24"), "dis": rgba("#222831"), "dis_hi": rgba("#2D3540"),
    # Semanticos
    "ok": rgba("#8FCB6B"), "ok_lo": rgba("#4E7E36"),
    "warn": rgba("#F3C969"), "warn_lo": rgba("#A87E25"),
    "err": rgba("#E06A5A"), "err_lo": rgba("#91382C"),
    "info": rgba("#8FD3FE"), "info_lo": rgba("#3D79A6"),
    "white": rgba("#F2F5F9"),
    "cream": rgba("#FFF8E8"),
    "muted": rgba("#8E9FB3"),
    "wood": rgba("#8A5A32"), "wood_hi": rgba("#B07A48"), "wood_lo": rgba("#54341A"),
    "stone": rgba("#7D8A9C"), "stone_hi": rgba("#A8B5C7"), "stone_lo": rgba("#4B5563"),
    "terra": rgba("#B5533C"), "terra_hi": rgba("#D67158"), "terra_lo": rgba("#783222"),
    "leaf": rgba("#5E8C3E"), "leaf_hi": rgba("#87BA5B"), "leaf_lo": rgba("#395923"),
}

def new_img(w, h, fill=T):
    return Image.new("RGBA", (w, h), fill)

def rect(img, x0, y0, x1, y1, col):
    px = img.load()
    w, h = img.size
    for y in range(max(0, y0), min(h, y1)):
        for x in range(max(0, x0), min(w, x1)):
            px[x, y] = col

def hline(img, x0, x1, y, col):
    rect(img, x0, y, x1, y + 1, col)

def vline(img, x, y0, y1, col):
    rect(img, x, y0, x + 1, y1, col)

def save_png(img, path):
    img.save(path, "PNG")

# =========================================================================
# 1. TEXTURAS 9-SLICE E ORNAMENTOS
# =========================================================================

def make_panel_bg():
    # 64x64, Border: 24 -> miolo [24..40) uniforme em C["bg"]
    w, h = 64, 64
    img = new_img(w, h, C["bg"])
    px = img.load()
    # Contorno externo 2px
    rect(img, 0, 0, w, 2, C["out"])
    rect(img, 0, h - 2, w, h, C["out"])
    rect(img, 0, 0, 2, h, C["out"])
    rect(img, w - 2, 0, w, h, C["out"])
    # Moldura chanfrada (px 2..6)
    rect(img, 2, 2, w - 2, 6, C["frame_mid"])
    rect(img, 2, h - 6, w - 2, h - 2, C["frame_dark"])
    rect(img, 2, 2, 6, h - 2, C["frame_mid"])
    rect(img, w - 6, 2, w - 2, h - 2, C["frame_dark"])
    # Highlight superior e esquerdo (px 2..3)
    hline(img, 2, w - 2, 2, C["frame_hi"])
    vline(img, 2, 2, h - 2, C["frame_hi"])
    # Filete dourado fino interno (px 6)
    hline(img, 6, w - 6, 6, C["gold_mid"])
    hline(img, 6, w - 6, h - 7, C["gold_lo"])
    vline(img, 6, 6, h - 6, C["gold_mid"])
    vline(img, w - 7, 6, h - 6, C["gold_lo"])
    # Sombra interna (px 7)
    hline(img, 7, w - 7, 7, C["out"])
    hline(img, 7, w - 7, h - 8, C["out"])
    vline(img, 7, 7, h - 7, C["out"])
    vline(img, w - 8, 7, h - 7, C["out"])

    # Cantoneiras douradas L-shaped nos 4 cantos (cabem em 0..16, bem dentro de Border: 24)
    def draw_corner(flip_x, flip_y):
        def put(x, y, col):
            rx = (w - 1 - x) if flip_x else x
            ry = (h - 1 - y) if flip_y else y
            px[rx, ry] = col
        # Braco horizontal e vertical em L (comprimento 14, largura 4)
        for x in range(1, 15):
            for y in range(1, 5):
                if x == 1 or y == 1 or (x == 14) or (y == 4 and x >= 4):
                    put(x, y, C["out"])
                elif y == 2 or x == 2:
                    put(x, y, C["gold_spec"] if (x < 6 and y < 4) else C["gold_bright"])
                else:
                    put(x, y, C["gold_hi"])
        for y in range(1, 15):
            for x in range(1, 5):
                if x == 1 or y == 1 or (y == 14) or (x == 4 and y >= 4):
                    put(x, y, C["out"])
                elif x == 2 or y == 2:
                    put(x, y, C["gold_spec"] if (y < 6 and x < 4) else C["gold_bright"])
                else:
                    put(x, y, C["gold_hi"])
        # Rebite interno no canto (5..8)
        for x in range(5, 9):
            for y in range(5, 9):
                if x in (5, 8) or y in (5, 8):
                    put(x, y, C["gold_lo"])
                else:
                    put(x, y, C["gold_bright"])
        # Chanfro externo 1px transparente no vertice extremo
        put(0, 0, T)

    for fx in (False, True):
        for fy in (False, True):
            draw_corner(fx, fy)

    save_png(img, os.path.join(OUT, "PanelBg.png"))

def make_header_bg():
    # 128x56, HorizontalBorder: 32, VerticalBorder: 0 -> miolo x in [32..96) constante por linha
    w, h = 128, 56
    img = new_img(w, h, C["header_bg"])
    hline(img, 0, w, 0, C["out"])
    hline(img, 0, w, 1, C["header_hi"])
    rect(img, 0, 2, w, 8, C["header_bg"])
    rect(img, 0, h - 10, w, h - 4, C["header_lo"])
    # Filete dourado inferior
    hline(img, 0, w, h - 4, C["gold_bright"])
    hline(img, 0, w, h - 3, C["gold_mid"])
    hline(img, 0, w, h - 2, C["gold_lo"])
    hline(img, 0, w, h - 1, C["out"])
    # Detalhes laterais dentro de [0..32) e [96..128)
    for x in (0, w - 1):
        vline(img, x, 0, h, C["out"])
    for x in (1, w - 2):
        vline(img, x, 1, h - 4, C["frame_hi"])
    # Diamantes dourados sutis nas pontas do filete (x=10..15 e x=112..117)
    for cx in (12, w - 13):
        rect(img, cx - 2, h - 5, cx + 3, h - 2, C["gold_spec"])
        rect(img, cx - 1, h - 6, cx + 2, h - 1, C["gold_bright"])
    save_png(img, os.path.join(OUT, "HeaderBg.png"))

def make_decor_top():
    # 160x12 fixo — ornamento superior dourado estilo Common.ui
    w, h = 160, 12
    img = new_img(w, h, T)
    cx = w // 2
    # Barra horizontal afilada
    hline(img, 12, w - 12, 6, C["out"])
    hline(img, 8, w - 8, 7, C["out"])
    hline(img, 14, w - 14, 7, C["gold_mid"])
    hline(img, 24, w - 24, 8, C["gold_bright"])
    hline(img, 14, w - 14, 9, C["gold_lo"])
    hline(img, 10, w - 10, 10, C["out"])
    # Escudo/losango central
    for dy, half in [(-4, 2), (-3, 4), (-2, 6), (-1, 8), (0, 10), (1, 8), (2, 6), (3, 4), (4, 2)]:
        y = 6 + dy
        if 0 <= y < h:
            hline(img, cx - half - 1, cx + half + 1, y, C["out"])
            if half >= 2:
                hline(img, cx - half, cx + half, y, C["gold_hi"] if dy <= 0 else C["gold_mid"])
            if half >= 4:
                hline(img, cx - half + 2, cx + half - 2, y, C["gold_spec"] if dy < 0 else C["gold_bright"])
    # Gema central esmeralda
    rect(img, cx - 2, 4, cx + 2, 8, C["pri_hi"])
    rect(img, cx - 1, 5, cx + 1, 7, C["ok"])
    save_png(img, os.path.join(OUT, "DecorTop.png"))

def make_decor_bottom():
    # 160x10 fixo — ornamento inferior dourado
    w, h = 160, 10
    img = new_img(w, h, T)
    cx = w // 2
    hline(img, 16, w - 16, 1, C["out"])
    hline(img, 18, w - 18, 2, C["gold_bright"])
    hline(img, 18, w - 18, 3, C["gold_mid"])
    hline(img, 24, w - 24, 4, C["gold_lo"])
    hline(img, 16, w - 16, 5, C["out"])
    for dy, half in [(0, 8), (1, 6), (2, 4), (3, 2)]:
        y = 3 + dy
        if y < h:
            hline(img, cx - half - 1, cx + half + 1, y, C["out"])
            if half >= 2:
                hline(img, cx - half, cx + half, y, C["gold_bright"] if dy < 2 else C["gold_mid"])
    save_png(img, os.path.join(OUT, "DecorBottom.png"))

def make_card(filename, bg_col, hi_col, border_col, gold_corners=False):
    # 32x32, Border: 8 -> miolo [8..24) uniforme em bg_col
    w, h = 32, 32
    img = new_img(w, h, bg_col)
    px = img.load()
    # Contorno 1px
    hline(img, 0, w, 0, C["out"])
    hline(img, 0, w, h - 1, C["out"])
    vline(img, 0, 0, h, C["out"])
    vline(img, w - 1, 0, h, C["out"])
    # Borda interna 1px
    hline(img, 1, w - 1, 1, border_col)
    hline(img, 1, w - 1, h - 2, C["frame_dark"])
    vline(img, 1, 1, h - 1, border_col)
    vline(img, w - 2, 1, h - 1, border_col)
    # Highlight sutil superior
    hline(img, 2, w - 2, 2, hi_col)
    if gold_corners:
        for (cx, cy) in [(1, 1), (w - 4, 1), (1, h - 4), (w - 4, h - 4)]:
            rect(img, cx, cy, cx + 3, cy + 3, C["gold_bright"])
            px[cx + 1, cy + 1] = C["gold_spec"]
    save_png(img, os.path.join(OUT, filename))

def make_button(filename, fill_col, hi_col, lo_col, state="default", border_override=None):
    # 32x32, Border: 8 -> miolo [8..24) uniforme em fill_col
    w, h = 32, 32
    img = new_img(w, h, fill_col)
    px = img.load()
    # Contorno externo 1px
    hline(img, 1, w - 1, 0, C["out"])
    hline(img, 1, w - 1, h - 1, C["out"])
    vline(img, 0, 1, h - 1, C["out"])
    vline(img, w - 1, 1, h - 1, C["out"])
    # Cantos chanfrados 1px transparente puro
    px[0, 0] = px[w - 1, 0] = px[0, h - 1] = px[w - 1, h - 1] = T
    px[1, 1] = px[w - 2, 1] = px[1, h - 2] = px[w - 2, h - 2] = C["out"]

    top_col = lo_col if state == "pressed" else hi_col
    bot_col = hi_col if state == "pressed" else lo_col

    # Chanfro 2px topo/esq e baixo/dir
    hline(img, 2, w - 2, 1, top_col)
    hline(img, 2, w - 2, 2, top_col)
    vline(img, 1, 2, h - 2, top_col)
    vline(img, 2, 2, h - 2, top_col)

    hline(img, 2, w - 2, h - 2, bot_col)
    hline(img, 2, w - 2, h - 3, bot_col)
    vline(img, w - 2, 2, h - 2, bot_col)
    vline(img, w - 3, 2, h - 2, bot_col)

    if border_override:
        hline(img, 2, w - 2, 1, border_override)
        hline(img, 2, w - 2, h - 2, border_override)
        vline(img, 1, 2, h - 2, border_override)
        vline(img, w - 2, 2, h - 2, border_override)

    # Rebites sutis nos cantos internos (pos 4, dentro de Border: 8)
    rivet = hi_col if state != "pressed" else lo_col
    for (rx, ry) in [(4, 4), (w - 5, 4), (4, h - 5), (w - 5, h - 5)]:
        px[rx, ry] = rivet

    save_png(img, os.path.join(OUT, filename))

def make_close_buttons():
    for suffix, bg, hi, lo, xcol in [
        ("Default", C["dng"], C["dng_hi"], C["dng_lo"], C["cream"]),
        ("Hover", C["dng_hov"], C["dng_hov_hi"], C["dng_lo"], C["white"]),
        ("Pressed", C["dng_prs"], C["dng_lo"], C["dng_hi"], C["gold_bright"]),
    ]:
        img = new_img(32, 32, bg)
        px = img.load()
        hline(img, 1, 31, 0, C["out"]); hline(img, 1, 31, 31, C["out"])
        vline(img, 0, 1, 31, C["out"]); vline(img, 31, 1, 31, C["out"])
        px[0, 0] = px[31, 0] = px[0, 31] = px[31, 31] = T
        px[1, 1] = px[30, 1] = px[1, 30] = px[30, 30] = C["out"]
        hline(img, 2, 30, 1, hi); hline(img, 2, 30, 2, hi)
        vline(img, 1, 2, 30, hi); vline(img, 2, 2, 30, hi)
        hline(img, 2, 30, 29, lo); hline(img, 2, 30, 30, lo)
        vline(img, 29, 2, 30, lo); vline(img, 30, 2, 30, lo)
        # X nitido 14x14 com sombra 1px
        off = 1 if suffix == "Pressed" else 0
        for i in range(12):
            for dx in (0, 1, 2):
                px[9 + i + dx, 10 + i + off] = C["out"]
                px[20 - i + dx, 10 + i + off] = C["out"]
        for i in range(12):
            for dx in (0, 1):
                px[9 + i + dx, 9 + i + off] = xcol
                px[20 - i + dx, 9 + i + off] = xcol
        save_png(img, os.path.join(OUT, f"BtnClose_{suffix}.png"))

def make_tabs():
    # 32x32, Border: 6 -> miolo [6..26) uniforme
    for name, bg, bdr, active in [
        ("Tab_Inactive.png", C["tab_bg"], C["tab_border"], False),
        ("Tab_Hover.png", C["tab_hover"], C["frame_hi"], False),
        ("Tab_Active.png", C["tab_act"], C["frame_hi"], True),
    ]:
        w, h = 32, 32
        img = new_img(w, h, bg)
        hline(img, 0, w, 0, C["out"])
        vline(img, 0, 0, h, C["out"])
        vline(img, w - 1, 0, h, C["out"])
        hline(img, 1, w - 1, 1, bdr)
        vline(img, 1, 1, h, bdr)
        vline(img, w - 2, 1, h, bdr)
        if active:
            hline(img, 1, w - 1, h - 4, C["gold_spec"])
            hline(img, 1, w - 1, h - 3, C["gold_bright"])
            hline(img, 1, w - 1, h - 2, C["gold_mid"])
            hline(img, 0, w, h - 1, C["out"])
        else:
            hline(img, 0, w, h - 1, C["out"])
            hline(img, 1, w - 1, h - 2, C["frame_dark"])
        save_png(img, os.path.join(OUT, name))

def make_chips():
    # 24x24, Border: 6 -> miolo [6..18) uniforme
    for name, bg, bdr, hi in [
        ("Chip_Inactive.png", C["tab_bg"], C["card_border"], C["frame_mid"]),
        ("Chip_Hover.png", C["card_hi"], C["frame_hi"], C["frame_hi"]),
        ("Chip_Active.png", C["gld"], C["gold_bright"], C["gold_spec"]),
    ]:
        w, h = 24, 24
        img = new_img(w, h, bg)
        px = img.load()
        hline(img, 1, w - 1, 0, C["out"])
        hline(img, 1, w - 1, h - 1, C["out"])
        vline(img, 0, 1, h - 1, C["out"])
        vline(img, w - 1, 1, h - 1, C["out"])
        px[0, 0] = px[w - 1, 0] = px[0, h - 1] = px[w - 1, h - 1] = T
        hline(img, 1, w - 1, 1, hi)
        hline(img, 1, w - 1, h - 2, bdr)
        vline(img, 1, 1, h - 1, bdr)
        vline(img, w - 2, 1, h - 1, bdr)
        save_png(img, os.path.join(OUT, name))

def make_inputs():
    # 32x32, Border: 6 -> miolo [6..26) uniforme
    for name, bdr in [("InputBg.png", C["input_border"]), ("InputFocusBg.png", C["gold_bright"])]:
        w, h = 32, 32
        img = new_img(w, h, C["input_bg"])
        hline(img, 0, w, 0, C["out"]); hline(img, 0, w, h - 1, C["out"])
        vline(img, 0, 0, h, C["out"]); vline(img, w - 1, 0, h, C["out"])
        hline(img, 1, w - 1, 1, bdr); hline(img, 1, w - 1, h - 2, bdr)
        vline(img, 1, 1, h - 1, bdr); vline(img, w - 2, 1, h - 1, bdr)
        # Sombra interna topo
        hline(img, 2, w - 2, 2, C["out"])
        vline(img, 2, 2, h - 2, C["out"])
        save_png(img, os.path.join(OUT, name))

def make_bars():
    # 16x16, Border: 4 -> miolo [4..12) uniforme
    w, h = 16, 16
    track = new_img(w, h, C["bar_track"])
    hline(track, 0, w, 0, C["out"]); hline(track, 0, w, h - 1, C["out"])
    vline(track, 0, 0, h, C["out"]); vline(track, w - 1, 0, h, C["out"])
    hline(track, 1, w - 1, 1, C["frame_dark"]); hline(track, 1, w - 1, h - 2, C["card_border"])
    vline(track, 1, 1, h - 1, C["frame_dark"]); vline(track, w - 2, 1, h - 1, C["frame_dark"])
    save_png(track, os.path.join(OUT, "BarTrack.png"))

    for name, fill, hi, lo in [
        ("BarFill.png", C["pri_hi"], C["ok"], C["pri_lo"]),
        ("BarFillGold.png", C["gold_hi"], C["gold_spec"], C["gold_lo"]),
        ("BarFillInfo.png", C["info_lo"], C["info"], C["frame_dark"]),
        ("BarFillDanger.png", C["dng"], C["err"], C["dng_lo"]),
        ("BarEffect.png", C["gold_bright"], C["gold_spec"], C["gold_mid"]),
    ]:
        img = new_img(w, h, fill)
        hline(img, 0, w, 0, hi)
        hline(img, 0, w, 1, hi)
        hline(img, 0, w, h - 1, lo)
        hline(img, 0, w, h - 2, lo)
        vline(img, 0, 0, h, hi)
        vline(img, w - 1, 0, h, lo)
        save_png(img, os.path.join(OUT, name))

def make_tooltip():
    # 24x24, Border: 6
    w, h = 24, 24
    img = new_img(w, h, C["tooltip_bg"])
    hline(img, 0, w, 0, C["out"]); hline(img, 0, w, h - 1, C["out"])
    vline(img, 0, 0, h, C["out"]); vline(img, w - 1, 0, h, C["out"])
    hline(img, 1, w - 1, 1, C["gold_mid"]); hline(img, 1, w - 1, h - 2, C["gold_lo"])
    vline(img, 1, 1, h - 1, C["gold_mid"]); vline(img, w - 2, 1, h - 1, C["gold_lo"])
    save_png(img, os.path.join(OUT, "TooltipBg.png"))

def make_separator():
    # 32x4, HorizontalBorder: 8, VerticalBorder: 0
    w, h = 32, 4
    img = new_img(w, h, T)
    hline(img, 0, w, 1, C["card_border"])
    hline(img, 0, w, 2, C["out"])
    # Pontas douradas dentro de [0..8) e [24..32)
    hline(img, 0, 6, 1, C["gold_mid"])
    hline(img, w - 6, w, 1, C["gold_mid"])
    hline(img, 0, 2, 1, C["gold_bright"])
    hline(img, w - 2, w, 1, C["gold_bright"])
    save_png(img, os.path.join(OUT, "Separator.png"))

def make_scrollbar():
    # 12x24, Border: 4
    w, h = 12, 24
    st = new_img(w, h, C["bg_deep"])
    vline(st, 0, 0, h, C["out"]); vline(st, w - 1, 0, h, C["out"])
    vline(st, 1, 0, h, C["frame_dark"]); vline(st, w - 2, 0, h, C["frame_dark"])
    save_png(st, os.path.join(OUT, "ScrollTrack.png"))

    for name, fill, hi, lo in [
        ("ScrollThumb.png", C["card_border"], C["frame_hi"], C["frame_dark"]),
        ("ScrollThumb_Hover.png", C["gold_mid"], C["gold_bright"], C["gold_lo"]),
    ]:
        img = new_img(w, h, fill)
        hline(img, 0, w, 0, C["out"]); hline(img, 0, w, h - 1, C["out"])
        vline(img, 0, 0, h, C["out"]); vline(img, w - 1, 0, h, C["out"])
        hline(img, 1, w - 1, 1, hi); vline(img, 1, 1, h - 1, hi)
        hline(img, 1, w - 1, h - 2, lo); vline(img, w - 2, 1, h - 1, lo)
        save_png(img, os.path.join(OUT, name))

# =========================================================================
# 2. ICONES PIXEL ART 16x16 -> 32x32 (2x NEAREST) e 64x64 (4x NEAREST)
# =========================================================================

PAL = {
    ".": T,
    "O": C["out"],
    "G": C["gold_bright"],
    "g": C["gold_mid"],
    "Y": C["gold_spec"],
    "d": C["gold_lo"],
    "W": C["white"],
    "w": C["cream"],
    "S": C["stone"],
    "s": C["stone_hi"],
    "K": C["stone_lo"],
    "B": C["wood"],
    "b": C["wood_hi"],
    "k": C["wood_lo"],
    "T": C["terra"],
    "t": C["terra_hi"],
    "r": C["terra_lo"],
    "R": C["err"],
    "E": C["dng"],
    "e": C["dng_lo"],
    "L": C["leaf"],
    "l": C["leaf_hi"],
    "f": C["leaf_lo"],
    "P": C["pri"],
    "p": C["pri_hi"],
    "I": C["info"],
    "i": C["info_lo"],
    "M": C["muted"],
    "C": C["card"],
}

def render_icon(name, grid):
    assert len(grid) == 16, f"{name}: expected 16 rows, got {len(grid)}"
    base = new_img(16, 16, T)
    px = base.load()
    for y, row in enumerate(grid):
        assert len(row) == 16, f"{name} row {y}: expected 16 cols, got {len(row)}"
        for x, ch in enumerate(row):
            px[x, y] = PAL[ch]
    img32 = base.resize((32, 32), Image.Resampling.NEAREST)
    img64 = base.resize((64, 64), Image.Resampling.NEAREST)
    save_png(img32, os.path.join(ICONS_32, f"{name}.png"))
    save_png(img64, os.path.join(ICONS_64, f"{name}.png"))

ICONS = {
    # --- 8 Predios ---
    "Building_TownHall": [
        "......OOOO......",
        ".....OYYYYO.....",
        "....OGGGGGGO....",
        "....OggOOggO....",
        "...OOOOOOOOOO...",
        "..OssssssssssO..",
        ".OSSSSSSSSSSSSO.",
        ".OOKKKKKKKKKKOO.",
        "..OOsSOGGOsSOO..",
        "..OOsSOGGOsSOO..",
        "..OOsSOOOOsSOO..",
        "..OOsSOkkOsSOO..",
        "..OOsSObBOsSOO..",
        ".OOSSSSSSSSSSOO.",
        ".OOKKKKKKKKKKOO.",
        "..OOOOOOOOOOOO..",
    ],
    "Building_House": [
        ".......OO.......",
        "......OttO......",
        ".....OtTTtO.....",
        "....OtTTTTtO....",
        "...OtTTTTTTtO...",
        "..OtTTTTTTTTtO..",
        ".OrrrrrrrrrrrrO.",
        "..OObBBBBBBbOO..",
        "..OObBGGGGbBOO..",
        "..OObBGYGGbBOO..",
        "..OObBOOOObBOO..",
        "..OObBOkkObBOO..",
        "..OObBObBObBOO..",
        "..OOKKKKKKKKOO..",
        "..OOOOOOOOOOOO..",
        "................",
    ],
    "Building_BuilderHut": [
        "................",
        "....OOOOOO......",
        "...OssssssO.....",
        "..OsSSSSSSsO....",
        "..OOKKKKKKOO....",
        "......ObbO......",
        "......OBbO..OO..",
        "......OBbO.OGGO.",
        ".....OOBbOOGgGO.",
        "....OGOBbOGgGO..",
        "...OGgOBbOgGO...",
        "..OGgGOBbOGO....",
        "..OGGOOBbOO.....",
        "...OO..OO.......",
        "................",
        "................",
    ],
    "Building_Farm": [
        ".......OO.......",
        "......OYYO......",
        "....OOOGGOOO....",
        "...OYYOGGOYYO...",
        "...OGgOGGOgGO...",
        "....OOOGGOOO....",
        "...OYYOGGOYYO...",
        "...OGgOGGOgGO...",
        "....OOOGGOOO....",
        ".....OOGGOO.....",
        "......OggO......",
        ".....OOggOO.....",
        "....ObbggbbO....",
        "....OkkkkkkO....",
        ".....OOOOOO.....",
        "................",
    ],
    "Building_Lumberjack": [
        "................",
        "......OOOO......",
        ".....OssssO.....",
        "....OsSSSSsO....",
        "...OsSSKKOO.....",
        "...OOKKObBO.....",
        ".......ObBO.....",
        "......OObBO.....",
        "..OOOOOObBO.....",
        ".ObbBBBOBBO.....",
        ".OBkbbbOBBO.....",
        ".OBkbkbOBBO.....",
        ".OkkkkkOBBO.....",
        "..OOOOO.OO......",
        "................",
        "................",
    ],
    "Building_Warehouse": [
        "................",
        "................",
        "..OOOOOOOOOOOO..",
        ".ObbbbbbbbbbbbO.",
        ".OBBGGbbbbGGBBO.",
        ".OBBGGbbbbGGBBO.",
        ".OkkkkkkkkkkkkO.",
        ".OOBBGGGGGGGBOO.",
        ".OOBBGGYYGGBBOO.",
        ".OOBBGGddGGBBOO.",
        ".OOBBbbbbbbBBOO.",
        ".OOBBbbbbbbBBOO.",
        ".OOkkkkkkkkkkOO.",
        "..OOOOOOOOOOOO..",
        "................",
        "................",
    ],
    "Building_CourierHut": [
        "................",
        "................",
        ".OOOOOOOOOOOOOO.",
        "OwwwwwwwwwwwwwwO",
        "OwwOwwwwwwwwOwwO",
        "OwwwOwwwwwwOwwwO",
        "OwwwwOwwwwOwwwwO",
        "OwwwwwORROwwwwwO",
        "OwwwwOORROOwwwwO",
        "OwwwOwwOOwwOwwwO",
        "OwwOwwwwwwwwOwwO",
        "OwwwwwwwwwwwwwwO",
        "OssssssssssssssO",
        ".OOOOOOOOOOOOOO.",
        "................",
        "................",
    ],
    "Building_GuardPost": [
        "................",
        "...OOOOOOOOOO...",
        "..OGGGGGGGGGGO..",
        "..OGssssssssGO..",
        "..OGsSSSSSSsGO..",
        "..OGsSSGGSSsGO..",
        "..OGsSGGGGSsGO..",
        "..OGsSSGGSSsGO..",
        "...OGsSSSSsGO...",
        "...OGsSKKSsGO...",
        "....OGsKKsGO....",
        ".....OGKKGO.....",
        "......OGGO......",
        ".......OO.......",
        "................",
        "................",
    ],

    # --- 5 Eventos do Log ---
    "Event_Build": [
        "................",
        "...OOOOOOOO.....",
        "..OllllllllO....",
        "..OlLLLLLLlO....",
        "..OOffffffOO....",
        "......ObbO......",
        "......OBbO......",
        "......OBbO......",
        "......OBbO......",
        "......OBbO......",
        "......OBbO......",
        "......OBbO......",
        "......OkkO......",
        "......OOOO......",
        "................",
        "................",
    ],
    "Event_Colonist": [
        "................",
        ".....OOOOOO.....",
        "....OllllllO....",
        "...OlLLLLLLlO...",
        "...OObbbbbbOO...",
        "...ObObbbbObO...",
        "...ObbbbbbbbO...",
        "....ObbbbbbO....",
        ".....OOOOOO.....",
        "...OOIIIIIIOO...",
        "..OIIIIIIIIIIO..",
        "..OIIiiiiiiIIO..",
        "..OIIIIIIIIIIO..",
        "..OiiiiiiiiiiO..",
        "...OOOOOOOOOO...",
        "................",
    ],
    "Event_Resource": [
        "................",
        "................",
        ".....OOOOOO.....",
        "....OYYYYYYO....",
        "...OYYYYGGGG0...".replace("0","O"),
        "..OGGGGGgggggO..",
        ".OOggggggggggOO.",
        "OYYYYYYOOYYYYYYO",
        "OYYGGGG00YYGGGGO".replace("0","O"),
        "OGGgggg00GGggggO".replace("0","O"),
        "OddddddOOddddddO",
        ".OOOOOO..OOOOOO.",
        "................",
        "................",
        "................",
        "................",
    ],
    "Event_Alert": [
        ".......OO.......",
        "......ORRO......",
        ".....ORRRRO.....",
        "....ORRwwRRO....",
        "....ORRwwRRO....",
        "...ORRRwwRRRO...",
        "...ORRRwwRRRO...",
        "..ORRRRwwRRRRO..",
        "..ORRRRwwRRRRO..",
        ".ORRRRRRERRRRRO.",
        ".ORRRRRwwRRRRRO.",
        "ORRRRRRwwRRRRRRO",
        "OEEEEEEEEEEEEEEO",
        "OOOOOOOOOOOOOOOO",
        "................",
        "................",
    ],
    "Event_Milestone": [
        "................",
        "..OO.OOOOOOOO...",
        "..ObOGGGGGGGGO..",
        "..ObOGYYYYGGGO..",
        "..ObOGYGGYGGGO..",
        "..ObOGGGGGGGGO..",
        "..ObOGggggggGO..",
        "..ObO.OOOOOOO...",
        "..ObO...........",
        "..ObO...........",
        "..ObO...........",
        "..ObO...........",
        "..OkO...........",
        ".OOkkO..........",
        ".OOOOO..........",
        "................",
    ],

    # --- 6 Icones Gerais ---
    "Icon_Upgrade": [
        ".......OO.......",
        "......OYYO......",
        ".....OYYYYO.....",
        "....OYYGGYYO....",
        "...OYYOOOOYYO...",
        "..OYYO.OO.OYYO..",
        "..OOO.OYYO.OOO..",
        ".....OYYYYO.....",
        "....OYYGGYYO....",
        "...OYYGGGGYYO...",
        "..OYYOOGGOOYYO..",
        "..OOO.OGGO.OOO..",
        "......OGGO......",
        "......OggO......",
        "......OOOO......",
        "................",
    ],
    "Icon_Close": [
        "................",
        "................",
        "..OOO......OOO..",
        ".OwwwO....OwwwO.",
        ".OwwwwO..OwwwwO.",
        "..OwwwwOOwwwwO..",
        "...OwwwwwwwwO...",
        "....OwwwwwwO....",
        "....OwwwwwwO....",
        "...OwwwwwwwwO...",
        "..OwwwwOOwwwwO..",
        ".OwwwwO..OwwwwO.",
        ".OwwwO....OwwwO.",
        "..OOO......OOO..",
        "................",
        "................",
    ],
    "Icon_Filter": [
        "................",
        ".OOOOOOOOOOOOOO.",
        ".OssssssssssssO.",
        ".OSSSSSSSSSSSSO.",
        "..OOKKKKKKKKOO..",
        "...OSSSSSSSSO...",
        "....OSSSSSSO....",
        ".....OSSSSO.....",
        "......OSSO......",
        "......OSSO......",
        "......OSSO......",
        "......OSSO......",
        "......OKKO......",
        ".......OO.......",
        "................",
        "................",
    ],
    "Icon_Colonist": [
        "................",
        ".....OOOOOO.....",
        "....OllllllO....",
        "...OlLLLLLLlO...",
        "..OObbbbbbbbOO..",
        "..ObbObbbbObbO..",
        "..ObbbbbbbbbbO..",
        "...ObbOOOObbO...",
        "....ObbbbbbO....",
        "...OOppppppOO...",
        "..OppPPPPPPppO..",
        "..OpPPGGGGPPpO..",
        "..OpPPPPPPPPpO..",
        "...OOOOOOOOOO...",
        "................",
        "................",
    ],
    "Icon_Health": [
        "................",
        "................",
        "..OOOO....OOOO..",
        ".ORRRRO..ORRRRO.",
        "ORwwRRROORRRRRRO",
        "ORwRRRRRRRRRRRRO",
        "ORRRRRRRRRRRRRRO",
        "ORRRRRRRRRRRRRRO",
        ".ORRRRRRRRRRRRO.",
        "..ORRRRRRRRRRO..",
        "...ORRRRRRRRO...",
        "....ORRRRRRO....",
        ".....OEEEEO.....",
        "......OEEO......",
        ".......OO.......",
        "................",
    ],
    "Icon_Mood": [
        "................",
        "....OOOOOOOO....",
        "...OYYYYYYYYO...",
        "..OYYGGGGGGYYO..",
        ".OYYGGGGGGGGYYO.",
        ".OYYGOGGGGOGYYO.",
        ".OYYGOGGGGOGYYO.",
        ".OYYGGGGGGGGYYO.",
        ".OYYGGGGGGGGYYO.",
        ".OYYGOGGGGOGYYO.",
        ".OYYGGOOOOGGYYO.",
        "..OYYggggggYYO..",
        "...OggggggggO...",
        "....OOOOOOOO....",
        "................",
        "................",
    ],
}

def main():
    # 1. Texturas 9-slice
    make_panel_bg()
    make_header_bg()
    make_decor_top()
    make_decor_bottom()
    make_card("CardBg.png", C["card"], C["card_hi"], C["card_border"], gold_corners=False)
    make_card("CardHoverBg.png", C["card_hi"], C["frame_hi"], C["gold_hi"], gold_corners=True)

    # 4 variantes x 4 estados = 16 botoes
    variants = [
        ("BtnPrimary", C["pri"], C["pri_hi"], C["pri_lo"], C["pri_hov"], C["pri_hov_hi"], C["pri_prs"], C["ok"]),
        ("BtnGold", C["gld"], C["gld_hi"], C["gld_lo"], C["gld_hov"], C["gld_hov_hi"], C["gld_prs"], C["gold_spec"]),
        ("BtnSecondary", C["sec"], C["sec_hi"], C["sec_lo"], C["sec_hov"], C["sec_hov_hi"], C["sec_prs"], C["frame_hi"]),
        ("BtnDanger", C["dng"], C["dng_hi"], C["dng_lo"], C["dng_hov"], C["dng_hov_hi"], C["dng_prs"], C["err"]),
    ]
    for prefix, fill, hi, lo, hov, hov_hi, prs, hov_bdr in variants:
        make_button(f"{prefix}_Default.png", fill, hi, lo, "default")
        make_button(f"{prefix}_Hover.png", hov, hov_hi, lo, "hover", border_override=hov_bdr)
        make_button(f"{prefix}_Pressed.png", prs, hi, lo, "pressed")
        make_button(f"{prefix}_Disabled.png", C["dis"], C["dis_hi"], C["dis_lo"], "disabled")

    make_close_buttons()
    make_tabs()
    make_chips()
    make_inputs()
    make_bars()
    make_tooltip()
    make_separator()
    make_scrollbar()

    # 2. Icones 32x32 e 64x64
    for name, grid in ICONS.items():
        render_icon(name, grid)

    # 3. Copiar marcadores (markers_32) e mascaras (masks_64)
    for fn in sorted(os.listdir(os.path.join(FLAGS_SRC, "markers_32"))):
        if fn.endswith(".png"):
            shutil.copy2(os.path.join(FLAGS_SRC, "markers_32", fn), os.path.join(MARKERS_OUT, fn))
    for fn in sorted(os.listdir(os.path.join(FLAGS_SRC, "masks_64"))):
        if fn.endswith(".png"):
            shutil.copy2(os.path.join(FLAGS_SRC, "masks_64", fn), os.path.join(FLAGS_OUT, fn))

    # 4. Validacao automatica: zero pixels semitransparentes + miolo 9-slice uniforme
    total = 0
    semi_errors = []
    for root, _, files in os.walk(OUT):
        for fn in sorted(files):
            if not fn.endswith(".png"):
                continue
            p = os.path.join(root, fn)
            im = Image.open(p).convert("RGBA")
            total += 1
            bad = sum(1 for (_, _, _, a) in im.getdata() if 0 < a < 255)
            if bad > 0:
                semi_errors.append((os.path.relpath(p, OUT), bad))

    # Checar uniformidade de miolo 9-slice
    slice_checks = [
        ("PanelBg.png", 24, 24),
        ("HeaderBg.png", 32, 0),
        ("CardBg.png", 8, 8),
        ("CardHoverBg.png", 8, 8),
        ("BtnPrimary_Default.png", 8, 8),
        ("BtnGold_Default.png", 8, 8),
        ("BtnSecondary_Default.png", 8, 8),
        ("BtnDanger_Default.png", 8, 8),
        ("Tab_Active.png", 6, 6),
        ("Chip_Active.png", 6, 6),
        ("InputBg.png", 6, 6),
        ("BarTrack.png", 4, 4),
        ("BarFill.png", 4, 4),
        ("TooltipBg.png", 6, 6),
        ("Separator.png", 8, 0),
        ("ScrollTrack.png", 4, 4),
        ("ScrollThumb.png", 4, 4),
    ]
    slice_errors = []
    for fn, bx, by in slice_checks:
        im = Image.open(os.path.join(OUT, fn)).convert("RGBA")
        w, h = im.size
        px = im.load()
        if by > 0:
            ref = px[bx, by]
            for y in range(by, h - by):
                for x in range(bx, w - bx):
                    if px[x, y] != ref:
                        slice_errors.append((fn, x, y))
                        break
                else:
                    continue
                break
        else:
            # Estiramento apenas horizontal: cada linha y deve ser uniforme em [bx..w-bx)
            for y in range(h):
                ref = px[bx, y]
                for x in range(bx, w - bx):
                    if px[x, y] != ref:
                        slice_errors.append((fn, x, y))
                        break
                else:
                    continue
                break

    print(f"Total PNGs em HyColonies/: {total}")
    print(f"Erros de pixel semitransparente: {len(semi_errors)}", semi_errors[:10])
    print(f"Erros de miolo 9-slice: {len(slice_errors)}", slice_errors[:10])

if __name__ == "__main__":
    main()
