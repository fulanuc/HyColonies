#!/usr/bin/env python3
"""Folha de estilo do HyColonies. Pixel art desenhada em baixa resolução e ampliada
por escala inteira nearest-neighbor. Textos são renderizados em alta resolução."""
from PIL import Image, ImageDraw, ImageFont

OUT = "/workspace/hycolonies/docs/art/previews/style_sheet.png"
S = 4  # escala dos ícones 64px -> 256px

BG = "#1E1712"; PANEL = "#2B211A"; PANEL2 = "#352A21"; LINE = "#4A3A2C"
GOLD = "#F5D07A"; TEXT = "#F1E8D8"; MUTED = "#BBA98F"; INK = "#2A1A10"

F = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
FB = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
FM = "/usr/share/fonts/truetype/dejavu/DejaVuSansMono.ttf"
def font(sz, bold=False, mono=False):
    return ImageFont.truetype(FB if bold else (FM if mono else F), sz)

W, H = 2400, 2260
img = Image.new("RGB", (W, H), BG)
d = ImageDraw.Draw(img)

def panel(x, y, w, h, fill=PANEL):
    d.rounded_rectangle([x, y, x + w, y + h], radius=14, fill=fill, outline=LINE, width=3)

def text(x, y, s, sz=26, color=TEXT, bold=False, mono=False, anchor="la"):
    d.text((x, y), s, font=font(sz, bold, mono), fill=color, anchor=anchor)

def hx(c):
    c = c.lstrip("#"); return tuple(int(c[i:i+2], 16) for i in (0, 2, 4))
def lum(c):
    r, g, b = hx(c); return 0.299*r + 0.587*g + 0.114*b

# ---------------- pixel helpers ----------------
class Spr:
    def __init__(s, w, h):
        s.im = Image.new("RGBA", (w, h), (0, 0, 0, 0)); s.d = ImageDraw.Draw(s.im)
    def px(s, x, y, c):
        if 0 <= x < s.im.width and 0 <= y < s.im.height:
            s.im.putpixel((x, y), hx(c) + (255,))
    def rect(s, x0, y0, x1, y1, c):
        s.d.rectangle([x0, y0, x1, y1], fill=hx(c) + (255,))
    def outline(s, color=INK):
        """Contorno de 1px em volta de todo pixel opaco (4-vizinhança)."""
        src = s.im.copy(); p = src.load(); o = s.im.load()
        w, h = s.im.size; col = hx(color) + (255,)
        for y in range(h):
            for x in range(w):
                if p[x, y][3] == 0:
                    for dx, dy in ((1,0),(-1,0),(0,1),(0,-1)):
                        nx, ny = x+dx, y+dy
                        if 0 <= nx < w and 0 <= ny < h and p[nx, ny][3] and p[nx, ny][:3] != hx(color):
                            o[x, y] = col; break
    def paste(s, dst, x, y, scale):
        big = s.im.resize((s.im.width*scale, s.im.height*scale), Image.NEAREST)
        dst.paste(big, (x, y), big)

def cane(tier):
    s = Spr(64, 64)
    shaft = {1: ("#9A6A3C", "#C49A5E", "#6B4527"),
             2: ("#7A5230", "#A1723E", "#4E3320"),
             3: ("#5E4636", "#8A6A50", "#3B2B22"),
             4: ("#4A2E22", "#7A4E36", "#2E1B14")}[tier]
    gem = {1: ("#3FBF6A", "#7FE39C", "#1F7A45"),
           2: ("#6FD3E6", "#BDF0F8", "#2E8FA8"),
           3: ("#3E6FD8", "#8FB0F5", "#23408F"),
           4: ("#D8344A", "#F58A96", "#8E1E30")}[tier]
    metal = {1: ("#8A7A55", "#B8A878"), 2: ("#B07A3A", "#E0A860"),
             3: ("#A9B4BE", "#E2E8EE"), 4: ("#D9A93A", "#F8DC80")}[tier]
    base, light, dark = shaft
    # haste diagonal de baixo-esquerda para cima-direita, 5 px de largura
    for i in range(44):
        x = 12 + i; y = 56 - i
        for k in range(5):
            c = light if k == 0 else (dark if k == 4 else base)
            s.px(x + k, y, c)
    # anéis / acabamento
    def band(i, col, col2):
        x = 12 + i; y = 56 - i
        for k in range(-1, 6):
            s.px(x + k, y, col if k in (-1, 5) else col2)
            s.px(x + k + 1, y + 1, col2)
    if tier >= 1:
        # corda/fibra perto da base
        for i in (6, 8):
            x = 12 + i; y = 56 - i
            for k in range(5): s.px(x + k, y, "#CDB98A")
    if tier >= 2: band(16, metal[0], metal[1])
    if tier >= 3:
        band(24, metal[0], metal[1]); band(30, metal[0], metal[1])
    if tier >= 4: band(36, metal[0], metal[1])
    # cabeça: anel/mira
    cx, cy = 45, 17
    R = 8 if tier < 4 else 9
    for y in range(cy - R - 1, cy + R + 2):
        for x in range(cx - R - 1, cx + R + 2):
            r2 = (x - cx) ** 2 + (y - cy) ** 2
            if (R - 2) ** 2 <= r2 <= R ** 2:
                c = metal[1] if (x - cx) + (y - cy) < -2 else metal[0]
                s.px(x, y, c)
    if tier == 4:
        # coroa: três pontas
        for dx, hh in ((-5, 3), (0, 5), (5, 3)):
            for j in range(hh):
                s.px(cx + dx, cy - R - 1 - j, metal[1] if j == hh - 1 else metal[0])
                if dx == 0: s.px(cx + dx + 1, cy - R - 1 - j, metal[0])
    # gema no centro
    g = 3 if tier < 3 else 4
    for y in range(-g, g + 1):
        for x in range(-g, g + 1):
            if abs(x) + abs(y) <= g:
                c = gem[0]
                if x + y < -1: c = gem[1]
                if x + y > 2: c = gem[2]
                s.px(cx + x, cy + y, c)
    if tier >= 3:
        s.px(cx - 1, cy - 1, "#FFFFFF")
    s.outline()
    return s

def badge(kind, col):
    """Emblema 32x32 de profissão: disco da cor + símbolo desenhado em mapa de pixels."""
    s = Spr(32, 32)
    r_, g_, b_ = hx(col)
    dark = "#%02X%02X%02X" % (int(r_*0.65), int(g_*0.65), int(b_*0.65))
    lite = "#%02X%02X%02X" % (min(255,int(r_*1.25)), min(255,int(g_*1.25)), min(255,int(b_*1.25)))
    for y in range(32):
        for x in range(32):
            r2 = (x - 15.5) ** 2 + (y - 15.5) ** 2
            if r2 <= 14.5 ** 2:
                c = col
                if (x - 15.5) + (y - 15.5) < -8: c = lite
                if (x - 15.5) + (y - 15.5) > 9: c = dark
                s.px(x, y, c)
    M = {
     "builder": [  # martelo
        "................",
        "..############..",
        "..############..",
        "..####++++####..",
        "..####++++####..",
        "......++++......",
        "......+oo+......",
        "......+oo+......",
        "......+oo+......",
        "......+oo+......",
        "......+oo+......",
        "......+oo+......",
        "......+oo+......",
        "......+oo+......",
        "......++++......",
        "................"],
     "farmer": [  # espiga de trigo
        ".......##.......",
        "......#++#......",
        "...##.#++#.##...",
        "..#++##++##++#..",
        "..#+++#++#+++#..",
        "...##.#++#.##...",
        "..#++##++##++#..",
        "..#+++#++#+++#..",
        "...##.#++#.##...",
        "..#++##++##++#..",
        "..#+++#++#+++#..",
        "...###+oo+###...",
        "......+oo+......",
        "......+oo+......",
        "......+oo+......",
        ".......++......."],
     "logger": [  # machado
        "................",
        "....######......",
        "...########.....",
        "..####+++oo+....",
        ".#####+++oo+....",
        ".#####+++oo+....",
        ".#####+++oo+....",
        "..####+++oo+....",
        "...###+++oo+....",
        "....##+++oo+....",
        "......+oo+......",
        "......+oo+......",
        "......+oo+......",
        "......+oo+......",
        "......+oo+......",
        ".......++......."],
     "guard": [  # escudo
        "................",
        "..############..",
        "..#+oooooooo+#..",
        "..#+ooo++ooo+#..",
        "..#+ooo++ooo+#..",
        "..#+ooo++ooo+#..",
        "..#+ooo++ooo+#..",
        "..#+ooo++ooo+#..",
        "...#+oo++oo+#...",
        "...#+oo++oo+#...",
        "....#+o++o+#....",
        ".....#+oo+#.....",
        "......#++#......",
        ".......##.......",
        "................",
        "................"],
     "courier": [  # bolsa a tiracolo
        "................",
        "................",
        ".....######.....",
        "....#+....+#....",
        "....#+....+#....",
        "..############..",
        "..#oooooooooo#..",
        "..#oooooooooo#..",
        "..############..",
        "..#oooo+oooooo#.",
        "..#oooo+oooooo#.",
        "..#oooooooooo#..",
        "..#oooooooooo#..",
        "..############..",
        "................",
        "................"],
     "miner": [  # picareta
        "................",
        "....########....",
        "..###++++++###..",
        ".##+++....+++##.",
        ".#+.........+.#.",
        "............+o+.",
        "...........+o+..",
        "..........+o+...",
        ".........+o+....",
        "........+o+.....",
        ".......+o+......",
        "......+o+.......",
        ".....+o+........",
        "....+o+.........",
        "....++..........",
        "................"],
     "smith": [  # bigorna
        "................",
        "................",
        "..#############.",
        ".##############.",
        "..####oooooo##..",
        ".....######.....",
        ".....+oooo+.....",
        ".....+oooo+.....",
        "....#+oooo+#....",
        "...#+oooooo+#...",
        "..############..",
        "..#oooooooooo#..",
        "..############..",
        "................",
        "................",
        "................"],
     "merchant": [  # moedas empilhadas
        "................",
        "................",
        ".....######.....",
        "...##gggggg##...",
        "..#gggGGGGggg#..",
        "..############..",
        "..#GGGGGGGGGG#..",
        "..############..",
        "..#GGGGGGGGGG#..",
        "..############..",
        "..#GGGGGGGGGG#..",
        "...##########...",
        ".....######.....",
        "................",
        "................",
        "................"],
     "resident": [  # casa
        "................",
        ".......##.......",
        "......#++#......",
        ".....#++++#.....",
        "....#++++++#....",
        "...#++++++++#...",
        "..#++++++++++#..",
        ".##############.",
        "..#oooooooooo#..",
        "..#ooo####ooo#..",
        "..#ooo#dd#ooo#..",
        "..#ooo#dd#ooo#..",
        "..#ooo#dd#ooo#..",
        "..############..",
        "................",
        "................"],
    }[kind]
    pal = {"#": "#F6EEDC", "+": "#CFC2A6", "o": "#E9DFC8", "g": "#F8DC80", "G": "#D9A93A", "d": "#3B2617"}
    ox = 16 - len(M[0]) // 2; oy = 16 - len(M) // 2
    for j, row in enumerate(M):
        for i, ch in enumerate(row):
            if ch != ".":
                c = pal[ch]
                if kind == "resident" and ch in "+#" and j < 7:
                    c = "#C8553D" if ch == "+" else "#8E3326"
                s.px(ox + i, oy + j, c)
    s.outline()
    return s

def building(kind, level, style):
    """Silhueta 48x40 de prédio por tipo/nível (estudo de forma, não é o blueprint)."""
    P = style
    s = Spr(48, 40)
    wall, walld, roof, roofd, trim, found = P["wall"], P["wall_d"], P["roof"], P["roof_d"], P["trim"], P["found"]
    G = 37  # linha do chão
    LOG = "#9A6A3C"; LOGD = "#6B4527"; LOGL = "#C49A5E"
    DOOR = "#3B2617"

    def box(x0, y0, x1, y1, c): s.rect(x0, y0, x1, y1, c)
    def walls(x0, x1, top):
        box(x0, top, x1, G, wall)
        box(x1 - 2, top, x1, G, walld)
        box(x0, G - 1, x1, G, found)
        if P.get("timber"):
            for x in range(x0, x1 + 1, 5): box(x, top, x, G - 1, trim)
            box(x0, top, x1, top, trim)
    def gable(x0, x1, ybase, hgt, snow=False):
        """Telhado de duas águas: sobe 1 px a cada passo."""
        half = (x1 - x0) / 2.0
        for j in range(hgt + 1):
            inset = int(round(j * half / hgt))
            y = ybase - j
            xa, xb = x0 + inset, x1 - inset
            if xb < xa: break
            box(xa, y, xb, y, roof)
            mid = (x0 + x1) // 2
            box(max(mid + 1, xa), y, xb, y, roofd)
        # beiral
        box(x0, ybase + 1, x1, ybase + 1, roofd)
    def shed(x0, x1, ybase, hgt):
        """Telhado de uma água subindo para a direita."""
        wdt = x1 - x0
        for i in range(wdt + 1):
            j = int(round(i * hgt / wdt))
            box(x0 + i, ybase - j, x0 + i, ybase, roof)
            box(x0 + i, ybase - j, x0 + i, ybase - j, roofd)
        box(x0, ybase + 1, x1, ybase + 1, roofd)
    def door(cx, w=3, h=6):
        box(cx - w // 2, G - h, cx + w // 2, G - 1, DOOR)
    def win(x, y, level):
        box(x, y, x + 2, y + 2, "#FFB23A" if level >= 3 else "#6E8A99")
    def chimney(x, ytop, ybot):
        box(x, ytop, x + 2, ybot, found); box(x + 2, ytop, x + 2, ybot, "#5E6166" if found != "#5E6166" else found)

    if kind == "town_hall":
        x0, x1 = 6, 41
        top = 27 - (level - 1)
        walls(x0, x1, top)
        gable(x0 - 2, x1 + 2, top - 1, 8)
        door(24, 5, 7)
        if level >= 2:
            win(x0 + 4, top + 3, level); win(x1 - 6, top + 3, level)
        if level >= 3:
            # torre central com sino
            tx0, tx1 = 20, 27
            ttop = top - 15
            box(tx0, ttop, tx1, top - 4, wall); box(tx1 - 1, ttop, tx1, top - 4, walld)
            box(23, ttop + 3, 24, ttop + 6, DOOR)  # sino
            box(22, ttop + 6, 25, ttop + 6, "#D9A93A")
            for j in range(4):
                box(tx0 - 1 + j, ttop - 1 - j, tx1 + 1 - j, ttop - 1 - j, roof if j < 2 else roofd)
        if level >= 4:
            box(x0 + 2, top + 1, x0 + 3, top + 7, "#3E6B4F")
            box(x1 - 3, top + 1, x1 - 2, top + 7, "#3E6B4F")
            box(10, G - 2, 37, G - 2, found)
    elif kind == "house":
        x0, x1 = 12, 35
        top = 27 if level < 4 else 23
        walls(x0, x1, top)
        gable(x0 - 2, x1 + 2, top - 1, 8)
        door(23)
        if level >= 2: win(x0 + 3, top + 3, level)
        if level >= 3:
            win(x1 - 5, top + 3, level); chimney(x1 - 6, top - 8, top - 2)
        if level >= 4:
            win(x0 + 3, top + 8, level); win(x1 - 5, top + 8, level)
            box(x0 - 1, top + 6, x1 + 1, top + 6, trim)
    elif kind == "builder":
        # galpão aberto à esquerda, telhado de uma água
        x0, x1 = 9, 40
        top = 25
        walls(x0 + 8, x1, top)
        shed(x0 - 1, x1 + 1, top - 1, 6)
        box(x0, top - 1, x0 + 1, G, trim)          # poste
        door(x0 + 12)
        if level >= 2:
            # bancada e tábuas
            box(x0 + 2, G - 3, x0 + 7, G - 3, LOGL); box(x0 + 2, G - 2, x0 + 2, G, trim); box(x0 + 7, G - 2, x0 + 7, G, trim)
        if level >= 3:
            chimney(x1 - 5, top - 9, top - 5)
            win(x1 - 6, top + 4, level)
        if level >= 4:
            # andaime lateral
            box(x1 + 2, G - 10, x1 + 3, G, trim); box(x1 - 1, G - 10, x1 + 5, G - 9, trim); box(x1 - 1, G - 5, x1 + 5, G - 4, trim)
    elif kind == "farm":
        x0, x1 = 20, 43
        top = 25
        walls(x0, x1, top)
        gable(x0 - 2, x1 + 2, top - 1, 11)
        # porta dupla do celeiro
        box(29, G - 8, 34, G - 1, DOOR); box(31, G - 8, 32, G - 1, LOGD)
        # canteiros
        rows = 1 if level == 1 else 2
        for r_ in range(rows):
            y = G - 1 - r_ * 0
            for x in range(3, 18, 3):
                box(x, G - 2 - r_ * 0, x + 1, G - 1, "#5E6E2A" if level >= 2 else LOGD)
        if level >= 2:
            for x in range(3, 18, 3): box(x, G - 5, x + 1, G - 4, "#8A9A3E")
        if level >= 3:
            win(x1 - 5, top + 3, level)
            # fardo de feno
            box(4, G - 9, 9, G - 6, "#D9B85A"); box(4, G - 7, 9, G - 7, "#B08E3A")
        if level >= 4:
            # espantalho
            box(16, G - 11, 16, G - 6, trim); box(14, G - 10, 18, G - 10, trim); box(15, G - 13, 17, G - 12, "#C9A46A")
    elif kind == "lumber":
        # abrigo aberto com pilhas de toras
        x0, x1 = 22, 44
        top = 24
        box(x0, top, x1, G, wall); box(x1 - 2, top, x1, G, walld)
        shed(x0 - 3, x1 + 2, top - 1, 5)
        box(x0, top, x0 + 1, G, trim); box(x1 - 1, top, x1, G, trim)
        # toras empilhadas (vista de ponta)
        def logpile(x, y, n):
            for i in range(n):
                xx = x + i * 4
                box(xx, y - 3, xx + 3, y, LOG); box(xx + 1, y - 2, xx + 2, y - 1, LOGL); box(xx, y, xx + 3, y, LOGD)
        logpile(3, G, 4)
        if level >= 2: logpile(5, G - 4, 3)
        if level >= 3: logpile(7, G - 8, 2)
        if level >= 2:
            # toco com machado
            box(18, G - 3, 21, G, LOGD); box(18, G - 3, 21, G - 3, LOGL)
        if level >= 4:
            # serra / lâmina
            box(x0 + 6, top + 4, x0 + 14, top + 5, "#B9BCBE")
            for x in range(x0 + 6, x0 + 15, 2): s.px(x, top + 6, "#B9BCBE")
    elif kind == "warehouse":
        x0, x1 = 5, 42
        top = 25 - (level - 1) // 2
        walls(x0, x1, top)
        gable(x0 - 1, x1 + 1, top - 1, 6)
        # porta larga dupla
        box(19, G - 10, 28, G - 1, DOOR); box(23, G - 10, 24, G - 1, LOGD)
        box(19, G - 10, 28, G - 10, trim)
        if level >= 2:
            box(x0 + 2, G - 3, x0 + 5, G - 1, LOGL); box(x0 + 2, G - 2, x0 + 5, G - 2, LOGD)
        if level >= 3:
            # lanternim
            cx = 23
            box(cx - 3, top - 6, cx + 3, top - 3, wall); box(cx + 2, top - 6, cx + 3, top - 3, walld)
            box(cx - 4, top - 7, cx + 4, top - 7, roofd)
            box(x1 - 6, G - 4, x1 - 3, G - 1, LOGL); box(x1 - 6, G - 3, x1 - 3, G - 3, LOGD)
        if level >= 4:
            box(x0 + 2, G - 6, x0 + 5, G - 4, LOGL)
            box(x0 + 3, top + 2, x0 + 4, top + 7, "#3E6B4F")
    s.outline()
    return s

STYLES = {
    "medieval": dict(wall="#C9B08A", wall_d="#A48C68", roof="#9C4332", roof_d="#6E2E22", trim="#3B2617", found="#8C8F93", timber=True),
    "kweebec":  dict(wall="#77603A", wall_d="#5A4729", roof="#5E6E2A", roof_d="#3F4A1E", trim="#392715", found="#392715", timber=False),
    "desert":   dict(wall="#D9B27A", wall_d="#B98A55", roof="#2F8C8A", roof_d="#226866", trim="#7A5230", found="#C9A46A", timber=False),
    "nordic":   dict(wall="#5A3E2B", wall_d="#3F2B1E", roof="#3E4A57", roof_d="#2B333D", trim="#2F2A28", found="#6F7780", timber=False),
}

# =================== CABEÇALHO ===================
text(60, 40, "HyColonies — Folha de estilo", 60, GOLD, bold=True)
text(60, 118, "Paletas por estilo de cidade, City Canes T1–T4, emblemas de profissão, silhuetas de prédios e regras de ícone", 28, MUTED)
text(W - 60, 60, "Arteiro · 29/12/2026", 24, MUTED, anchor="ra")

# =================== PALETAS ===================
panel(40, 170, 2320, 640)
text(70, 190, "1. Paletas por estilo de cidade", 36, GOLD, bold=True)
palettes = [
    ("Medieval / Madeira", "padrão · Emerald Wilds · Cane T1",
     [("Viga", "#3B2617"), ("Parede", "#8A5A32"), ("Reboco", "#C49A5E"), ("Telhado", "#9C4332"), ("Telha sombra", "#6E2E22"), ("Pedra", "#8C8F93"), ("Bandeira", "#3E6B4F"), ("Ouro", "#F5D07A")]),
    ("Kweebec / Floresta", "vila nativa · madeira + musgo",
     [("Tronco", "#392715"), ("Casca", "#77603A"), ("Casca clara", "#8A7243"), ("Musgo escuro", "#3F4A1E"), ("Telhado vivo", "#5E6E2A"), ("Broto", "#8A9A3E"), ("Vela", "#FFA01C"), ("Âmbar", "#FFB23A")]),
    ("Deserto", "Howling Sands · Cane T2",
     [("Adobe", "#D9B27A"), ("Adobe sombra", "#B98A55"), ("Arenito", "#C9A46A"), ("Madeira", "#7A5230"), ("Toldo", "#2F8C8A"), ("Linho", "#E6D6B0"), ("Cerâmica", "#C8553D"), ("Cerâmica azul", "#3E6FA8")]),
    ("Nórdico / Neve", "Whisperfrost · Cane T3",
     [("Estrutura", "#2F2A28"), ("Tora", "#5A3E2B"), ("Tora clara", "#7A573A"), ("Telhado", "#3E4A57"), ("Telhado sombra", "#2B333D"), ("Neve", "#E8EEF3"), ("Gelo", "#8FD3FE"), ("Vermelho", "#C8452D")]),
    ("Devastado (opcional)", "Devastated Lands · Cane T4",
     [("Pedra vulcânica", "#3A3236"), ("Pedra clara", "#55484A"), ("Metal", "#4B4F57"), ("Brasa", "#D9482B"), ("Chama", "#FF7A1C"), ("Vinho", "#8E2F3C"), ("Tinta", "#2A1A10"), ("Cinza", "#8C8F93")]),
]
for i, (name, sub, cols) in enumerate(palettes):
    y = 250 + i * 110
    text(70, y + 8, name, 28, TEXT, bold=True)
    text(70, y + 46, sub, 20, MUTED)
    for j, (lab, c) in enumerate(cols):
        x = 470 + j * 236
        d.rectangle([x, y, x + 220, y + 62], fill=c, outline=INK, width=3)
        tc = INK if lum(c) > 150 else "#FFFFFF"
        text(x + 110, y + 31, c, 22, tc, mono=True, anchor="mm")
        text(x + 110, y + 80, lab, 19, MUTED, anchor="mm")

# =================== CITY CANES ===================
panel(40, 830, 1240, 640)
text(70, 850, "2. City Canes T1–T4 (estudo 64×64, ×4)", 36, GOLD, bold=True)
tiers = [(1, "T1 · Esmeralda", "Common", "#3FBF6A"), (2, "T2 · Zephyr", "Uncommon", "#6FD3E6"),
         (3, "T3 · Safira", "Rare", "#3E6FD8"), (4, "T4 · Rubi", "Epic", "#D8344A")]
for i, (t, lab, q, gc) in enumerate(tiers):
    x = 80 + i * 300
    d.rounded_rectangle([x, 915, x + 280, 915 + 290], radius=10, fill="#3A2E24", outline=LINE, width=3)
    cane(t).paste(img, x + 12, 930, S)
    text(x + 140, 1232, lab, 28, TEXT, bold=True, anchor="mm")
    d.rectangle([x + 60, 1256, x + 84, 1280], fill=gc, outline=INK, width=2)
    text(x + 96, 1268, q, 22, MUTED, anchor="lm")
text(70, 1306, "Mesma silhueta e ângulo nos 4 tiers; o tier se lê pela gema e pelo acabamento.", 22, MUTED)
text(70, 1370, "Tamanho nativo (64 px):", 22, MUTED)
for i in range(4):
    cane(i + 1).paste(img, 330 + i * 76, 1348, 1)

# =================== PROFISSÕES ===================
panel(1300, 830, 1060, 640)
text(1330, 850, "3. Emblemas de profissão (32×32, ×4)", 36, GOLD, bold=True)
profs = [("builder", "Construtor", "#E0A030"), ("farmer", "Fazendeiro", "#7FAF3A"), ("logger", "Lenhador", "#B5432E"),
         ("guard", "Guarda", "#3E5F9E"), ("courier", "Entregador", "#C98A4B"), ("miner", "Minerador", "#8C8F93"),
         ("smith", "Ferreiro", "#5A4A45"), ("merchant", "Mercador", "#8E4A8E"), ("resident", "Morador", "#CDB98A")]
for i, (k, lab, c) in enumerate(profs):
    cx = 1330 + (i % 3) * 340
    cy = 915 + (i // 3) * 180
    badge(k, c).paste(img, cx, cy, 4)
    text(cx + 144, cy + 40, lab, 28, TEXT, bold=True)
    text(cx + 144, cy + 78, c, 22, MUTED, mono=True)

# =================== PRÉDIOS ===================
panel(40, 1490, 1500, 730)
text(70, 1510, "4. Silhuetas de prédios por tipo e nível (estudo de forma)", 36, GOLD, bold=True)
cols_k = [("town_hall", "Prefeitura"), ("house", "Casa"), ("builder", "Cab. Construtor"),
          ("farm", "Fazenda"), ("lumber", "Acamp. Lenhador"), ("warehouse", "Armazém")]
for j, (k, lab) in enumerate(cols_k):
    text(300 + j * 205 + 96, 1578, lab, 22, TEXT, bold=True, anchor="mm")
for lv in range(1, 5):
    y = 1600 + (lv - 1) * 150
    text(80, y + 75, f"Nível {lv}", 26, GOLD, bold=True, anchor="lm")
    for j, (k, lab) in enumerate(cols_k):
        x = 300 + j * 205
        d.rectangle([x, y, x + 192, y + 140], fill="#3A2E24", outline=LINE, width=2)
        building(k, lv, STYLES["medieval"]).paste(img, x + 24, y + 10, 3)
text(70, 2196, "Estilo Medieval/Madeira. Nível sobe por material e detalhe (torre, chaminé, lanternim), não só por tamanho.", 20, MUTED)

# =================== ESTILOS + REGRAS ===================
panel(1560, 1490, 800, 730)
text(1590, 1510, "5. Mesma Prefeitura, 4 estilos", 34, GOLD, bold=True)
for i, (sk, lab) in enumerate([("medieval", "Medieval"), ("kweebec", "Kweebec"), ("desert", "Deserto"), ("nordic", "Nórdico")]):
    x = 1590 + (i % 2) * 380
    y = 1565 + (i // 2) * 200
    d.rectangle([x, y, x + 360, y + 180], fill="#3A2E24", outline=LINE, width=2)
    building("town_hall", 4, STYLES[sk]).paste(img, x + 12, y + 10, 4)
    text(x + 276, y + 90, lab, 28, TEXT, bold=True, anchor="mm")

text(1590, 1975, "6. Regras de ícone", 34, GOLD, bold=True)
rules = [
    "• 64×64 para item/bloco; 128×128 para modelo/NPC",
    "• Ampliar só em escala inteira, nearest-neighbor",
    "• Sem anti-aliasing: alpha 0 ou 255 na borda",
    "• Contorno de 1 px em #2A1A10, fechado",
    "• Diagonais com passo constante (sem serrilhado)",
    "• Luz de cima-esquerda; até 4 tons por material",
    "• Vista isométrica igual à dos ícones do jogo",
    "• Margem de 3–4 px; cores só das paletas acima",
]
for i, r_ in enumerate(rules):
    text(1590, 2025 + i * 24, r_, 20, TEXT)

img.save(OUT)
print("saved", OUT, img.size)
