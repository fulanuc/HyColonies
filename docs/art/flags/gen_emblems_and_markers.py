#!/usr/bin/env python3
"""Gera máscaras de emblema (32x32 e 64x64), folha de exemplos de emblemas e marcadores de mapa (16/24/32 px)."""
import os
import math
from PIL import Image, ImageDraw, ImageFont

OUT = "/workspace/hycolonies/docs/art/flags"
for sub in ["masks_32", "masks_64", "markers_16", "markers_24", "markers_32"]:
    os.makedirs(os.path.join(OUT, sub), exist_ok=True)

# === PALETA OFICIAL DE 16 CORES (alinhada com ColonyColor.java) ===
PALETTE = [
    ("white",        "Branco",         "#F2F2F2"),
    ("light_gray",   "Cinza Claro",    "#B8BCC2"),
    ("gray",         "Cinza",          "#6E7378"),
    ("black",        "Preto",          "#23252A"),
    ("red",          "Vermelho",       "#C8322E"),
    ("light_red",    "Vermelho Claro", "#F08A80"),
    ("orange",       "Laranja",        "#E8862A"),
    ("yellow",       "Amarelo",        "#F2CF3E"),
    ("light_green",  "Verde Claro",    "#8ED35A"),
    ("green",        "Verde",          "#3E8E41"),
    ("cyan",         "Ciano",          "#2FB5B5"),
    ("light_blue",   "Azul Claro",     "#7FC4F0"),
    ("blue",         "Azul",           "#2F55B8"),
    ("purple",       "Roxo",           "#7B3FB5"),
    ("pink",         "Rosa",           "#EE8FC0"),
    ("light_orange", "Laranja Claro",  "#F5B874"),
]
PAL_MAP = {cid: tuple(int(hx[i:i+2], 16) for i in (1, 3, 5)) for cid, _, hx in PALETTE}

# Cores-chave da máscara
KEY_PRIMARY    = (255, 0, 0, 255)      # #FF0000 -> Cor primária
KEY_SECONDARY  = (0, 255, 0, 255)      # #00FF00 -> Cor secundária
KEY_PRI_SHADE  = (0, 0, 255, 255)      # #0000FF -> Sombra da primária (75%)
KEY_SEC_SHADE  = (0, 255, 255, 255)    # #00FFFF -> Sombra da secundária (75%)
KEY_OUTLINE    = (42, 26, 16, 255)     # #2A1A10 -> Contorno fixo (Tinta do STYLE_GUIDE)
TRANSPARENT    = (0, 0, 0, 0)

# Cores UI do STYLE_GUIDE / HyColonies
UI_BG      = (18, 24, 34)      # #121822
UI_CARD    = (27, 36, 50)      # #1B2432
UI_BORDER  = (56, 72, 94)      # #38485E
UI_GOLD    = (245, 208, 122)   # #F5D07A
UI_BLUE    = (143, 211, 254)   # #8FD3FE
UI_TEXT    = (226, 234, 242)   # #E2EAF2
UI_MUTED   = (154, 168, 184)   # #9AA8B8
TINTA      = (42, 26, 16, 255) # #2A1A10

def load_font(size):
    for p in [
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
        "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf",
    ]:
        if os.path.exists(p):
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()

def load_font_reg(size):
    for p in [
        "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
        "/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf",
    ]:
        if os.path.exists(p):
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()

F_TITLE = load_font(22)
F_SUB   = load_font_reg(13)
F_HEAD  = load_font(15)
F_LABEL = load_font(12)
F_SMALL = load_font_reg(11)
F_TINY  = load_font_reg(10)

def darken(rgb, factor=0.74):
    return (max(0, int(rgb[0]*factor)), max(0, int(rgb[1]*factor)), max(0, int(rgb[2]*factor)), 255)

def lighten(rgb, factor=1.18):
    return (min(255, int(rgb[0]*factor)), min(255, int(rgb[1]*factor)), min(255, int(rgb[2]*factor)), 255)

# === FORMA DO ESCUDO 32x32 (heráldico limpo, simétrico, margem 2 px) ===
def inside_shield_32(x, y):
    # Topo y=2..17: largura x=4..27 (24 px de largura)
    if y < 2 or y > 29:
        return False
    if y <= 16:
        return 4 <= x <= 27
    # Curva suave até a ponta em y=29 (x=15..16)
    t = (y - 16) / 13.0  # 0..1
    half = 11.5 * (1.0 - (t ** 1.55))
    cx = 15.5
    return abs(x - cx) <= half + 0.35

def build_shield_base_32():
    """Retorna matriz 32x32 de bool: interior do escudo e borda 1 px."""
    interior = [[inside_shield_32(x, y) for x in range(32)] for y in range(32)]
    outline = [[False]*32 for _ in range(32)]
    for y in range(32):
        for x in range(32):
            if interior[y][x]:
                # se algum vizinho 4-conectado está fora, vira contorno
                for dx, dy in ((-1,0),(1,0),(0,-1),(0,1)):
                    nx, ny = x+dx, y+dy
                    if nx < 0 or nx >= 32 or ny < 0 or ny >= 32 or not interior[ny][nx]:
                        outline[y][x] = True
                        break
    fill = [[interior[y][x] and not outline[y][x] for x in range(32)] for y in range(32)]
    return fill, outline

SHIELD_FILL, SHIELD_OUTLINE = build_shield_base_32()

# === 12 PADRÕES DE EMBLEMA (alinhados com EmblemPattern.java) ===
PATTERNS = [
    ("stripes_h", "Listras Horiz."),
    ("stripes_v", "Listras Vert."),
    ("cross",     "Cruz"),
    ("saltire",   "Aspa (X)"),
    ("chevron",   "Chevron"),
    ("border",    "Bordadura"),
    ("diamond",   "Losango"),
    ("sun",       "Sol"),
    ("tree",      "Arvore Kweebec"),
    ("star",      "Estrela"),
    ("tower",     "Torre"),
    ("wheat",     "Trigo"),
]

def pattern_secondary_pixel(pid, x, y):
    """Retorna True se (x, y) no interior do escudo 32x32 pertence à cor secundária."""
    cx, cy = 15.5, 14.0
    if pid == "stripes_h":
        # Três faixas horizontais equilibradas: faixa central e barra inferior
        return (10 <= y <= 15) or (21 <= y <= 24)
    if pid == "stripes_v":
        # Três listras verticais
        return (5 <= x <= 9) or (14 <= x <= 17) or (22 <= x <= 26)
    if pid == "cross":
        return (13 <= x <= 18) or (11 <= y <= 16)
    if pid == "saltire":
        d1 = abs((x - 15.5) - (y - 14.5))
        d2 = abs((x - 15.5) + (y - 14.5))
        return d1 <= 2.3 or d2 <= 2.3
    if pid == "chevron":
        # V apontando para cima
        dy = y - (8 + abs(x - 15.5) * 0.95)
        return 0 <= dy <= 4.2
    if pid == "border":
        # Moldura interna de 3 px seguindo a silhueta do escudo
        for dx in range(-3, 4):
            for dy in range(-3, 4):
                nx, ny = x + dx, y + dy
                if 0 <= nx < 32 and 0 <= ny < 32:
                    if SHIELD_OUTLINE[ny][nx] and (dx*dx + dy*dy <= 10):
                        return True
        return False
    if pid == "diamond":
        return (abs(x - 15.5) / 8.0 + abs(y - 14.5) / 9.5) <= 1.0
    if pid == "sun":
        dx, dy = x - 15.5, y - 14.0
        dist = math.hypot(dx, dy)
        if dist <= 4.3:
            return True
        # 8 raios nítidos
        if 5.2 <= dist <= 8.8:
            ang = math.atan2(dy, dx)
            # 8 raios igualmente espaçados (0, 45, 90...)
            step = math.pi / 4.0
            diff = abs(((ang + step/2) % step) - step/2)
            return diff < 0.19
        return False
    if pid == "tree":
        # Árvore/folha estilo Kweebec: copa arredondada com 3 lóbulos + tronco com raízes
        # Tronco
        if 14 <= x <= 17 and 17 <= y <= 24:
            return True
        # Raízes
        if y == 24 and (12 <= x <= 19):
            return True
        if y == 25 and (x in (11, 12, 19, 20)):
            return True
        # Copa (3 círculos formando silhueta orgânica Kweebec)
        if math.hypot(x - 15.5, y - 10.0) <= 4.8:
            return True
        if math.hypot(x - 11.2, y - 13.5) <= 3.7:
            return True
        if math.hypot(x - 19.8, y - 13.5) <= 3.7:
            return True
        if 11 <= x <= 20 and 12 <= y <= 16:
            return True
        return False
    if pid == "star":
        # Estrela de 5 pontas nítida centrada em (15.5, 14.5)
        dx, dy = x - 15.5, y - 14.5
        ang = math.atan2(dy, dx) + math.pi / 2.0  # ponta pra cima em 0
        dist = math.hypot(dx, dy)
        sector = 2.0 * math.pi / 5.0
        a = abs(((ang + sector/2.0) % sector) - sector/2.0)
        # Raio interpolado entre ponta (8.8) e vale (3.6)
        r_outer, r_inner = 8.8, 3.6
        t = a / (sector / 2.0)
        r_lim = r_outer * (1 - t) + r_inner * t
        return dist <= r_lim
    if pid == "tower":
        # Torre de castelo com 3 ameias + porta arqueada (recortada na primária)
        # Ameias (y=6..8)
        if 6 <= y <= 8 and (9 <= x <= 11 or 14 <= x <= 17 or 20 <= x <= 22):
            return True
        # Topo largo (y=9..11)
        if 9 <= y <= 11 and 9 <= x <= 22:
            return True
        # Corpo (y=12..23)
        if 12 <= y <= 23 and 10 <= x <= 21:
            # Recorte da porta e janela (volta pra primária)
            if 14 <= x <= 17 and 18 <= y <= 23:
                return False
            if 15 <= x <= 16 and 13 <= y <= 15:
                return False
            return True
        # Base (y=24)
        if y == 24 and 9 <= x <= 22 and not (14 <= x <= 17):
            return True
        return False
    if pid == "wheat":
        # Espiga de trigo heráldica: haste central + 4 pares de grãos inclinados + topo
        if 15 <= x <= 16 and 10 <= y <= 25:
            return True
        # Grão do topo
        if 14 <= x <= 17 and 6 <= y <= 9:
            return True
        # Pares de grãos laterais (4 andares)
        for row_y in (9, 13, 17, 21):
            # Esquerda (inclinado pra cima-esquerda)
            if (x in (11, 12, 13) and y in (row_y, row_y+1)) or (x in (10, 11) and y == row_y-1):
                return True
            # Direita (espelhado)
            if (x in (18, 19, 20) and y in (row_y, row_y+1)) or (x in (20, 21) and y == row_y-1):
                return True
        return False
    return False

def make_emblem_mask_32(pid):
    img = Image.new("RGBA", (32, 32), TRANSPARENT)
    px = img.load()
    for y in range(32):
        for x in range(32):
            if SHIELD_OUTLINE[y][x]:
                px[x, y] = KEY_OUTLINE
            elif SHIELD_FILL[y][x]:
                is_sec = pattern_secondary_pixel(pid, x, y)
                # Sombra sutil na borda direita e inferior (luz vem de cima-esquerda)
                is_shade = (
                    (x + 1 < 32 and SHIELD_OUTLINE[y][x + 1])
                    or (y + 1 < 32 and SHIELD_OUTLINE[y + 1][x])
                )
                if is_sec:
                    px[x, y] = KEY_SEC_SHADE if is_shade else KEY_SECONDARY
                else:
                    px[x, y] = KEY_PRI_SHADE if is_shade else KEY_PRIMARY
    return img

def tint_emblem(mask_img, pri_id, sec_id):
    pri = PAL_MAP[pri_id]
    sec = PAL_MAP[sec_id]
    pri_s = darken(pri, 0.74)
    sec_s = darken(sec, 0.74)
    out = Image.new("RGBA", mask_img.size, TRANSPARENT)
    src = mask_img.load()
    dst = out.load()
    w, h = mask_img.size
    for y in range(h):
        for x in range(w):
            c = src[x, y]
            if c[3] == 0:
                continue
            if c == KEY_PRIMARY:
                dst[x, y] = (pri[0], pri[1], pri[2], 255)
            elif c == KEY_SECONDARY:
                dst[x, y] = (sec[0], sec[1], sec[2], 255)
            elif c == KEY_PRI_SHADE:
                dst[x, y] = pri_s
            elif c == KEY_SEC_SHADE:
                dst[x, y] = sec_s
            else:
                dst[x, y] = c
    return out

# Gera e salva todas as máscaras 32x32 e 64x64
MASKS_32 = {}
for pid, _ in PATTERNS:
    m32 = make_emblem_mask_32(pid)
    m64 = m32.resize((64, 64), Image.NEAREST)
    m32.save(os.path.join(OUT, "masks_32", f"emblem_{pid}_32.png"))
    m64.save(os.path.join(OUT, "masks_64", f"emblem_{pid}_64.png"))
    MASKS_32[pid] = m32

# === FOLHA DE EXEMPLOS DE EMBLEMAS (12 padrões x 3 combinações + paleta 16 cores) ===
COMBOS = [
    ("red",    "yellow"),      # Clássico imperial
    ("green",  "yellow"),      # Emerald Wilds / Kweebec
    ("blue",   "white"),       # Nobre / Marítimo
    ("purple", "light_orange"),# Real / Arcano
    ("black",  "orange"),      # Forja / Devastado
    ("cyan",   "white"),       # Deserto / Oásis
    ("orange", "black"),       # Outono / Lenhador
    ("gray",   "light_blue"),  # Nórdico / Neve
    ("green",  "white"),       # Floresta
    ("red",    "white"),       # Guarda / Fortaleza
    ("blue",   "yellow"),      # Comércio / Sol
    ("pink",   "purple"),      # Festivo
]

def build_emblem_sheet():
    W, H = 1280, 940
    im = Image.new("RGBA", (W, H), UI_BG + (255,))
    dr = ImageDraw.Draw(im)

    # Cabeçalho
    dr.text((28, 20), "HyColonies — Padroes de Emblema (12 mascaras 2-cores) e Paleta da Colonia", fill=UI_GOLD, font=F_TITLE)
    dr.text((28, 50), "Mascara: #FF0000 = Primaria | #00FF00 = Secundaria | #0000FF/#00FFFF = Sombra 75% | #2A1A10 = Contorno fixo (32x32 e 64x64 px)", fill=UI_MUTED, font=F_SUB)

    # Grade 4 colunas x 3 linhas de padrões
    cols, rows = 4, 3
    card_w, card_h = 296, 196
    gap_x, gap_y = 14, 14
    start_x, start_y = 28, 82

    for idx, (pid, pname) in enumerate(PATTERNS):
        r, c = divmod(idx, cols)
        cx = start_x + c * (card_w + gap_x)
        cy = start_y + r * (card_h + gap_y)
        dr.rectangle([cx, cy, cx + card_w, cy + card_h], fill=UI_CARD, outline=UI_BORDER, width=1)
        dr.text((cx + 12, cy + 10), f"{pname}", fill=UI_GOLD, font=F_HEAD)
        dr.text((cx + 12, cy + 28), f"id: {pid}", fill=UI_MUTED, font=F_TINY)

        # Mostra a máscara 32x32 ampliada x2 (64x64) à esquerda
        m64 = MASKS_32[pid].resize((64, 64), Image.NEAREST)
        im.paste(m64, (cx + 12, cy + 52), m64)
        dr.text((cx + 18, cy + 120), "Mascara", fill=UI_MUTED, font=F_TINY)

        # 3 combinações de cor (cada uma 64x64)
        c_list = [
            COMBOS[idx % len(COMBOS)],
            COMBOS[(idx + 4) % len(COMBOS)],
            COMBOS[(idx + 8) % len(COMBOS)],
        ]
        for j, (p_id, s_id) in enumerate(c_list):
            t32 = tint_emblem(MASKS_32[pid], p_id, s_id)
            t64 = t32.resize((64, 64), Image.NEAREST)
            tx = cx + 88 + j * 66
            im.paste(t64, (tx, cy + 52), t64)
            # Duas bolinhas/quadradinhos com as cores usadas
            dr.rectangle([tx + 14, cy + 122, tx + 28, cy + 134], fill=PAL_MAP[p_id], outline=TINTA[:3])
            dr.rectangle([tx + 32, cy + 122, tx + 46, cy + 134], fill=PAL_MAP[s_id], outline=TINTA[:3])

        # Miniaturas 16x16 e 24x24 para comprovar legibilidade em tamanho pequeno
        ex_pri, ex_sec = c_list[0]
        t32 = tint_emblem(MASKS_32[pid], ex_pri, ex_sec)
        dr.text((cx + 12, cy + 150), "Escala 1:1 (32px):", fill=UI_MUTED, font=F_TINY)
        im.paste(t32, (cx + 114, cy + 146), t32)
        dr.text((cx + 158, cy + 150), "Mascara 32px:", fill=UI_MUTED, font=F_TINY)
        im.paste(MASKS_32[pid], (cx + 240, cy + 146), MASKS_32[pid])

    # Barra inferior: Paleta oficial de 16 cores (ColonyColor.java)
    py = 716
    dr.rectangle([28, py, W - 28, H - 24], fill=UI_CARD, outline=UI_BORDER, width=1)
    dr.text((42, py + 12), "Paleta Oficial da Colonia (16 cores — alinhada a ColonyColor.java e aos blocos Cloth_Block_Wool_* do Hytale 0.8.3)", fill=UI_BLUE, font=F_HEAD)

    sw_w, sw_h = 142, 66
    for i, (cid, cname, hx) in enumerate(PALETTE):
        row_i = i // 8
        col_i = i % 8
        sx = 42 + col_i * (sw_w + 8)
        sy = py + 44 + row_i * (sw_h + 12)
        rgb = PAL_MAP[cid]
        dr.rectangle([sx, sy, sx + sw_w, sy + 32], fill=rgb, outline=TINTA[:3], width=2)
        dr.text((sx + 2, sy + 36), f"{cname}", fill=UI_TEXT, font=F_SMALL)
        dr.text((sx + 2, sy + 50), f"{hx} ({cid})", fill=UI_MUTED, font=F_TINY)

    im.save(os.path.join(OUT, "emblemas_exemplos.png"))

build_emblem_sheet()

# === 3. ÍCONES DE MARCADOR DE PRÉDIO PARA O MAPA DO MUNDO (16, 24 e 32 px) ===
# Desenhados nativamente em grade 16x16 (pixel art limpo com contorno 1 px em #2A1A10),
# depois 32x32 desenhado com detalhe extra nítido e 24x24 desenhado em grade 24x24 dedicada
# para ZERO borrado e ZERO pixel semitransparente na borda.

C_TINTA   = (42, 26, 16, 255)    # #2A1A10 contorno
C_GOLD    = (245, 208, 122, 255) # #F5D07A ouro
C_GOLD_D  = (188, 144, 58, 255)  # sombra ouro
C_ROOF    = (156, 67, 50, 255)   # #9C4332 telha rubra
C_ROOF_D  = (110, 46, 34, 255)   # #6E2E22 telha sombra
C_WOOD    = (154, 106, 60, 255)  # #9A6A3C madeira clara
C_WOOD_M  = (107, 69, 39, 255)   # #6B4527 madeira média
C_WOOD_D  = (59, 38, 23, 255)    # #3B2617 casca
C_STONE   = (140, 143, 147, 255) # #8C8F93 pedra
C_STONE_L = (185, 188, 190, 255) # #B9BCBE pedra luz
C_STONE_D = (94, 97, 102, 255)   # #5E6166 pedra sombra
C_IRON    = (168, 178, 190, 255) # aço claro
C_IRON_D  = (96, 106, 118, 255)  # ferro escuro
C_LEAF    = (94, 110, 42, 255)   # #5E6E2A musgo
C_LEAF_L  = (138, 154, 62, 255)  # #8A9A3E broto
C_WHEAT   = (242, 207, 62, 255)  # trigo
C_WHEAT_D = (196, 154, 64, 255)  # trigo sombra
C_LINEN   = (230, 214, 176, 255) # #E6D6B0 linho
C_CYAN    = (47, 181, 181, 255)  # destaque entregador
C_BLUE    = (47, 85, 184, 255)   # destaque guarda
C_RED     = (200, 50, 46, 255)   # selo / destaque
C_AMBER   = (255, 178, 58, 255)  # janela acesa

# Sprites 16x16 desenhados pixel a pixel (string grid -> máxima nitidez em 16 px!)
CHAR_MAP = {
    ".": TRANSPARENT,
    "#": C_TINTA,
    "G": C_GOLD,
    "g": C_GOLD_D,
    "R": C_ROOF,
    "r": C_ROOF_D,
    "W": C_WOOD,
    "w": C_WOOD_M,
    "d": C_WOOD_D,
    "S": C_STONE_L,
    "s": C_STONE,
    "k": C_STONE_D,
    "I": C_IRON,
    "i": C_IRON_D,
    "L": C_LEAF_L,
    "l": C_LEAF,
    "Y": C_WHEAT,
    "y": C_WHEAT_D,
    "E": C_LINEN,
    "C": C_CYAN,
    "B": C_BLUE,
    "A": C_AMBER,
    "V": C_RED,
}

MARKERS_16_ART = {
    # 1. Prefeitura: torre com coroa/sino dourado e telhado rubro
    "town_hall": [
        ".......##.......",
        "......#GG#......",
        ".....#GggG#.....",
        "....##RRRR##....",
        "...#RRRRrrR#....",
        "..#RRRRrrrRR#...",
        "..###SSSS###....",
        "...#SsAAss#.....",
        "..##SsAAss##....",
        ".#SSssssssSS#...",
        ".#Sss#dd#ssS#...",
        ".#Sss#dw#ssS#...",
        ".#kkk#dw#kkk#...",
        ".############...",
        "................",
        "................",
    ],
    # 2. Casa: telhado de duas águas, chaminé e janela acesa
    "house": [
        "................",
        "..........###...",
        ".......##.#k#...",
        "......#RR##k#...",
        ".....#RRRR#k#...",
        "....#RRRRrr##...",
        "...#RRRRrrrR#...",
        "..#RRRRrrrrRR#..",
        "..##WWWWWWWW##..",
        "...#WW#AA#WW#...",
        "...#WW#AA#WW#...",
        "...#ww####ww#...",
        "...#ww#dd#ww#...",
        "...#kk#dw#kk#...",
        "...##########...",
        "................",
    ],
    # 3. Cabana do Construtor: martelo e esquadro cruzados sobre placa de madeira
    "builder_hut": [
        "................",
        "....#####.......",
        "...#IIIII#......",
        "...#IiiiI###....",
        "...###W####G#...",
        ".....#W#..#G#...",
        ".....#W#.#Gg#...",
        "....#WW##Gg#....",
        "....#Ww#Gg#.....",
        "...#Ww#Gg#......",
        "...#w#Gg###.....",
        "..#w#GggggG#....",
        "..#d########....",
        "..###...........",
        "................",
        "................",
    ],
    # 4. Fazenda: espiga de trigo dourada com folhas verdes
    "farm": [
        "................",
        ".......##.......",
        "......#YY#......",
        "....##YyyY##....",
        "...#YY#YY#YY#...",
        "...#yy#yy#yy#...",
        "...##Y#YY#Y##...",
        "...#YY#yy#YY#...",
        "....##YyyY##....",
        "...#LL#YY#LL#...",
        "..#LLl#yy#lLL#..",
        "...###l##l###...",
        "......#ll#......",
        "......#ll#......",
        ".......##.......",
        "................",
    ],
    # 5. Acampamento de Lenhador: machado cravado em tora
    "lumberjack": [
        "................",
        ".......####.....",
        "......#IIII#....",
        ".....#IIiiiI#...",
        ".....#Iii#WW#...",
        "......###WWw#...",
        "........#Www#...",
        "..######Www#....",
        ".#dEEEEwWw#.....",
        ".#dEwwEw##......",
        ".#dEEEEw#.......",
        ".#dwwwwd#.......",
        ".#dwwwwd#.......",
        ".#dddddd#.......",
        "..######........",
        "................",
    ],
    # 6. Armazém: baú reforçado com ferro e fecho dourado
    "warehouse": [
        "................",
        "................",
        "..############..",
        ".#IWWWWWWWWWWi#.",
        ".#IWwwwwwwwwWi#.",
        ".#IIIIIIIIIIII#.",
        ".#IWww#GG#wwWi#.",
        ".#IWww#Gg#wwWi#.",
        ".#Iwww####wwwi#.",
        ".#Iwwwwwwwwwwi#.",
        ".#Iwwwwwwwwwwi#.",
        ".#Iddddddddddi#.",
        ".#IIIIIIIIIIII#.",
        "..############..",
        "................",
        "................",
    ],
    # 7. Cabana do Entregador: encomenda / carta selada com lacre vermelho e asas/faixa ciano
    "courier_hut": [
        "................",
        "................",
        "..############..",
        ".#EEEEEEEEEEEE#.",
        ".#E#EEEEEEEE#E#.",
        ".#EE#EEEEEE#EE#.",
        ".#EEE#E##E#EEE#.",
        ".#EEEE#VV#EEEE#.",
        ".#EE#E#VV#E#EE#.",
        ".#E#EEE##EEE#E#.",
        ".#EEEEEEEEEEEE#.",
        ".#CCCCCCCCCCCC#.",
        "..############..",
        "................",
        "................",
        "................",
    ],
    # 8. Posto de Guarda: escudo com borda de aço e espada
    "guard_post": [
        ".......##.......",
        "......#II#......",
        "..####IiiI####..",
        ".#IIII####IIII#.",
        ".#I#BBBBBBBB#i#.",
        ".#I#BB#GG#BB#i#.",
        ".#I#BB#GG#BB#i#.",
        ".#I#BB#Gg#BB#i#.",
        "..#I#B#Gg#B#i#..",
        "..#I#BB##BB#i#..",
        "...#I#BBBB#i#...",
        "....#I#BB#i#....",
        ".....#I##i#.....",
        "......#Ii#......",
        ".......##.......",
        "................",
    ],
}

MARKER_META = [
    ("town_hall",     "Prefeitura"),
    ("house",         "Casa"),
    ("builder_hut",   "Construtor"),
    ("farm",          "Fazenda"),
    ("lumberjack",    "Lenhador"),
    ("warehouse",     "Armazem"),
    ("courier_hut",   "Entregador"),
    ("guard_post",    "Posto Guarda"),
    ("colony_center", "Colonia (Emblema)"),
]

def render_grid_16(grid):
    im = Image.new("RGBA", (16, 16), TRANSPARENT)
    px = im.load()
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            px[x, y] = CHAR_MAP[ch]
    return im

def make_marker_24_from_16(im16, badge_bg=None):
    """Cria marcador 24x24 limpo: pino/medalhão redondo de 22px com borda #2A1A10 + ícone 16x16 centralizado (sem redimensionamento fracionário!)."""
    im24 = Image.new("RGBA", (24, 24), TRANSPARENT)
    px = im24.load()
    cx, cy = 11.5, 11.5
    for y in range(24):
        for x in range(24):
            d = math.hypot(x - cx, y - cy)
            if d <= 11.3:
                if d >= 10.1:
                    px[x, y] = C_TINTA
                elif d >= 9.1:
                    px[x, y] = C_GOLD if badge_bg is None else badge_bg
                else:
                    px[x, y] = (32, 42, 56, 255)
    im24.paste(im16, (4, 4), im16)
    return im24

def make_colony_marker(size, pid="tree", pri="green", sec="yellow"):
    """Marcador da colônia com aro dourado e emblema tingido."""
    if size == 16:
        # Escudo compacto 16x16 com emblema simplificado
        im = Image.new("RGBA", (16, 16), TRANSPARENT)
        px = im.load()
        p_rgb = PAL_MAP[pri] + (255,)
        s_rgb = PAL_MAP[sec] + (255,)
        # Escudo 16x16 com aro dourado
        for y in range(1, 15):
            if y <= 8:
                hw = 5.5
            else:
                hw = 5.5 * (1 - ((y - 8) / 6.2) ** 1.4)
            for x in range(16):
                d = abs(x - 7.5)
                if d <= hw + 1.0:
                    if y == 1 or d >= hw:
                        px[x, y] = C_TINTA
                    elif y == 2 or d >= hw - 1.0:
                        px[x, y] = C_GOLD
                    else:
                        # Mini árvore/emblema no centro
                        is_s = (6 <= x <= 9 and 4 <= y <= 7) or (7 <= x <= 8 and 8 <= y <= 11)
                        px[x, y] = s_rgb if is_s else p_rgb
        px[7, 15] = C_TINTA
        px[8, 15] = C_TINTA
        return im
    elif size == 24:
        # Aro dourado 24x24 + emblema 16x16 centralizado
        im = Image.new("RGBA", (24, 24), TRANSPARENT)
        px = im.load()
        cx, cy = 11.5, 11.5
        for y in range(24):
            for x in range(24):
                d = math.hypot(x - cx, y - cy)
                if d <= 11.3:
                    if d >= 10.1:
                        px[x, y] = C_TINTA
                    elif d >= 8.7:
                        px[x, y] = C_GOLD
                    else:
                        px[x, y] = (24, 32, 44, 255)
        inner16 = make_colony_marker(16, pid, pri, sec)
        im.paste(inner16, (4, 4), inner16)
        return im
    else:
        # 32x32: usa diretamente a máscara oficial 32x32 com aro dourado
        t32 = tint_emblem(MASKS_32[pid], pri, sec)
        px = t32.load()
        # Troca pixels logo internos ao contorno por aro dourado no topo/laterais
        for y in range(32):
            for x in range(32):
                if SHIELD_FILL[y][x]:
                    near_out = any(
                        0 <= x+dx < 32 and 0 <= y+dy < 32 and SHIELD_OUTLINE[y+dy][x+dx]
                        for dx, dy in ((-1,0),(1,0),(0,-1),(0,1))
                    )
                    if near_out:
                        px[x, y] = C_GOLD
        return t32

MARKERS = {}
for mid, _ in MARKER_META:
    if mid == "colony_center":
        m16 = make_colony_marker(16, "tree", "green", "yellow")
        m24 = make_colony_marker(24, "tree", "green", "yellow")
        m32 = make_colony_marker(32, "tree", "green", "yellow")
    else:
        m16 = render_grid_16(MARKERS_16_ART[mid])
        m24 = make_marker_24_from_16(m16)
        m32 = m16.resize((32, 32), Image.NEAREST)
    m16.save(os.path.join(OUT, "markers_16", f"marker_{mid}_16.png"))
    m24.save(os.path.join(OUT, "markers_24", f"marker_{mid}_24.png"))
    m32.save(os.path.join(OUT, "markers_32", f"marker_{mid}_32.png"))
    MARKERS[mid] = (m16, m24, m32)

# Folha comparativa de marcadores de mapa
def build_markers_sheet():
    W, H = 1140, 680
    im = Image.new("RGBA", (W, H), UI_BG + (255,))
    dr = ImageDraw.Draw(im)

    dr.text((28, 20), "HyColonies — Icones de Marcador de Mapa (16, 24 e 32 px)", fill=UI_GOLD, font=F_TITLE)
    dr.text((28, 50), "Pixel art nitido, contorno 1 px em #2A1A10, sem anti-aliasing ou pixel semitransparente. Testado sobre fundo escuro (UI) e claro (mapa).", fill=UI_MUTED, font=F_SUB)

    # Cabeçalho da tabela
    ty = 92
    dr.rectangle([28, ty, W - 28, ty + 32], fill=(22, 30, 42), outline=UI_BORDER)
    headers = [
        (44,  "Predio / Tipo"),
        (240, "ID do Asset"),
        (470, "16x16"),
        (555, "24x24 (pin)"),
        (670, "32x32"),
        (770, "Ampliado x3 (48px) — Escuro / Grama / Pergaminho / Pino"),
    ]
    for hx, htxt in headers:
        dr.text((hx, ty + 8), htxt, fill=UI_BLUE, font=F_LABEL)

    row_h = 58
    for i, (mid, mname) in enumerate(MARKER_META):
        ry = ty + 36 + i * row_h
        bg = UI_CARD if i % 2 == 0 else (23, 31, 44)
        dr.rectangle([28, ry, W - 28, ry + row_h - 4], fill=bg, outline=(40, 52, 70))

        m16, m24, m32 = MARKERS[mid]
        dr.text((44, ry + 18), mname, fill=UI_TEXT, font=F_HEAD)
        dr.text((240, ry + 20), f"HyColonies_Map_{mid}.png", fill=UI_MUTED, font=F_SMALL)

        # 16x16 real
        dr.rectangle([476, ry + 16, 496, ry + 36], fill=(16, 22, 30), outline=UI_BORDER)
        im.paste(m16, (478, ry + 18), m16)

        # 24x24 real
        dr.rectangle([574, ry + 12, 602, ry + 40], fill=(16, 22, 30), outline=UI_BORDER)
        im.paste(m24, (576, ry + 14), m24)

        # 32x32 real
        dr.rectangle([672, ry + 8, 708, ry + 44], fill=(16, 22, 30), outline=UI_BORDER)
        im.paste(m32, (674, ry + 10), m32)

        # Ampliado x3 (48x48) sobre fundo escuro e sobre fundo mapa pergaminho/grama
        big_src = m16.resize((48, 48), Image.NEAREST) if mid != "colony_center" else m32.resize((48, 48), Image.NEAREST)
        # Fundo escuro
        dr.rectangle([780, ry + 3, 836, ry + 51], fill=(16, 22, 30), outline=UI_BORDER)
        im.paste(big_src, (784, ry + 3), big_src)
        # Fundo grama (mapa de dia)
        dr.rectangle([850, ry + 3, 906, ry + 51], fill=(104, 138, 72), outline=UI_BORDER)
        im.paste(big_src, (854, ry + 3), big_src)
        # Fundo pergaminho (planta)
        dr.rectangle([920, ry + 3, 976, ry + 51], fill=(214, 198, 160), outline=UI_BORDER)
        im.paste(big_src, (924, ry + 3), big_src)
        # Pino 24x24 ampliado x2 (48x48) sobre grama
        pin_big = m24.resize((48, 48), Image.NEAREST)
        dr.rectangle([990, ry + 3, 1046, ry + 51], fill=(104, 138, 72), outline=UI_BORDER)
        im.paste(pin_big, (994, ry + 3), pin_big)

    im.save(os.path.join(OUT, "marcadores_mapa.png"))

build_markers_sheet()

# Verificação automática: ZERO pixels semitransparentes (0 < alpha < 255) em todas as máscaras e marcadores!
semi_errors = []
for sub in ["masks_32", "masks_64", "markers_16", "markers_24", "markers_32"]:
    d = os.path.join(OUT, sub)
    for fn in sorted(os.listdir(d)):
        if fn.endswith(".png"):
            im_c = Image.open(os.path.join(d, fn)).convert("RGBA")
            bad = sum(1 for _, _, _, a in im_c.getdata() if 0 < a < 255)
            if bad > 0:
                semi_errors.append((sub + "/" + fn, bad))

print("Masks & markers gerados com sucesso!")
print("Semi-transparent pixel errors:", semi_errors)
