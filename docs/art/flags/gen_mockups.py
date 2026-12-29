#!/usr/bin/env python3
"""Gera os mockups de estandarte, planta da cidade, nome do colono colorido e a folha resumo.png."""
import os
import math
from PIL import Image, ImageDraw, ImageFont

OUT = "/workspace/hycolonies/docs/art/flags"

# Reusa paleta e utilitários do gerador 1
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

KEY_PRIMARY    = (255, 0, 0, 255)
KEY_SECONDARY  = (0, 255, 0, 255)
KEY_PRI_SHADE  = (0, 0, 255, 255)
KEY_SEC_SHADE  = (0, 255, 255, 255)
TINTA          = (42, 26, 16, 255)
TRANSPARENT    = (0, 0, 0, 0)

UI_BG      = (18, 24, 34)
UI_CARD    = (27, 36, 50)
UI_CARD2   = (34, 46, 64)
UI_BORDER  = (56, 72, 94)
UI_GOLD    = (245, 208, 122)
UI_BLUE    = (143, 211, 254)
UI_TEXT    = (226, 234, 242)
UI_MUTED   = (154, 168, 184)

def load_font(size, bold=True):
    paths = [
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf" if bold else "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
        "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf" if bold else "/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf",
    ]
    for p in paths:
        if os.path.exists(p):
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()

F_TITLE = load_font(22, True)
F_SUB   = load_font(13, False)
F_HEAD  = load_font(15, True)
F_LABEL = load_font(12, True)
F_SMALL = load_font(11, False)
F_TINY  = load_font(10, False)

def darken(rgb, f=0.74):
    return (max(0, int(rgb[0]*f)), max(0, int(rgb[1]*f)), max(0, int(rgb[2]*f)), 255)

def lighten(rgb, f=1.22):
    return (min(255, int(rgb[0]*f)), min(255, int(rgb[1]*f)), min(255, int(rgb[2]*f)), 255)

def tint_mask(pid, pri_id, sec_id):
    mask = Image.open(os.path.join(OUT, "masks_32", f"emblem_{pid}_32.png")).convert("RGBA")
    pri = PAL_MAP[pri_id]
    sec = PAL_MAP[sec_id]
    pri_s = darken(pri, 0.74)
    sec_s = darken(sec, 0.74)
    out = Image.new("RGBA", mask.size, TRANSPARENT)
    src, dst = mask.load(), out.load()
    for y in range(mask.height):
        for x in range(mask.width):
            c = src[x, y]
            if c[3] == 0:
                continue
            if c == KEY_PRIMARY: dst[x, y] = pri + (255,)
            elif c == KEY_SECONDARY: dst[x, y] = sec + (255,)
            elif c == KEY_PRI_SHADE: dst[x, y] = pri_s
            elif c == KEY_SEC_SHADE: dst[x, y] = sec_s
            else: dst[x, y] = c
    return out

def load_marker(mid, size=16):
    return Image.open(os.path.join(OUT, f"markers_{size}", f"marker_{mid}_{size}.png")).convert("RGBA")

# ==============================================================================
# 1. MOCKUP DO ESTANDARTE (banner vertical + blockymodel + Prefeitura & Guarda)
# ==============================================================================
def draw_vertical_banner_sprite(pid, pri_id, sec_id):
    """Sprite pixel art 32x64 de um estandarte vertical com mastro, trava e cauda chanfrada."""
    im = Image.new("RGBA", (32, 64), TRANSPARENT)
    px = im.load()
    pri = PAL_MAP[pri_id] + (255,)
    pri_d = darken(PAL_MAP[pri_id], 0.72)
    pri_l = lighten(PAL_MAP[pri_id], 1.15)
    sec = PAL_MAP[sec_id] + (255,)
    sec_d = darken(PAL_MAP[sec_id], 0.72)
    gold = (245, 208, 122, 255)
    gold_d = (188, 144, 58, 255)
    wood = (107, 69, 39, 255)
    wood_l = (154, 106, 60, 255)
    wood_d = (59, 38, 23, 255)
    iron = (110, 120, 132, 255)

    # Mastro vertical atrás (x=15..16, y=2..62)
    for y in range(2, 63):
        px[14, y] = TINTA
        px[15, y] = wood_l
        px[16, y] = wood_d
        px[17, y] = TINTA
    # Ponta dourada no topo (y=1..5)
    for y in range(1, 6):
        hw = 1 if y in (1, 5) else 2
        for x in range(15 - hw, 17 + hw):
            px[x, y] = TINTA if (x in (15-hw, 16+hw) or y == 1) else (gold if x <= 15 else gold_d)
    # Base de pedra/ferro do mastro (y=58..62)
    for y in range(58, 63):
        for x in range(12, 20):
            px[x, y] = TINTA if (x in (12, 19) or y in (58, 62)) else iron

    # Trava horizontal superior (y=8..10, x=3..28)
    for y in range(8, 11):
        for x in range(3, 29):
            if y in (8, 10) or x in (3, 28):
                px[x, y] = TINTA
            elif x in (4, 5, 26, 27):
                px[x, y] = gold if x < 16 else gold_d
            else:
                px[x, y] = wood_l if y == 9 and x < 16 else wood

    # Pano vertical (x=6..25, y=11..52) com cauda em V invertido (recorte no centro embaixo)
    emblem = tint_mask(pid, pri_id, sec_id)
    epx = emblem.load()

    for y in range(11, 53):
        # Cauda chanfrada em V de y=44..52
        cut = 0
        if y >= 44:
            cut = int((y - 43) * 0.9)
        for x in range(6, 26):
            # Recorte central na cauda
            if y >= 44 and abs(x - 15.5) < cut:
                continue
            is_edge = (
                x in (6, 25) or y == 11
                or (y == 52)
                or (y >= 44 and abs(x - 15.5) < cut + 1.1)
            )
            if is_edge:
                px[x, y] = TINTA
            elif x in (7, 24) or y == 12:
                # Franja/borda dourada fina
                px[x, y] = gold if x < 16 else gold_d
            else:
                # Leve dobra vertical de tecido (luz à esquerda, sombra à direita)
                if x <= 10:
                    c = pri_l
                elif x >= 21:
                    c = pri_d
                else:
                    c = pri
                # Aplica a cor secundária do emblema no centro (y=16..42 -> mapeado do escudo 32x32)
                ey = int((y - 14) * 32 / 28)
                ex = int((x - 5) * 32 / 22)
                if 0 <= ex < 32 and 0 <= ey < 32:
                    ec = epx[ex, ey]
                    if ec[3] == 255 and ec != TINTA:
                        # Se o pixel no emblema for secundário (ou sombra secundária), usa no pano
                        if ec[:3] == PAL_MAP[sec_id]:
                            c = sec_d if x >= 21 else sec
                        elif ec == darken(PAL_MAP[sec_id], 0.74):
                            c = sec_d
                px[x, y] = c
    return im

def draw_iso_banner_block(pid, pri_id, sec_id):
    """Prévia isométrica pixel art (80x96) de como o blockymodel 1x2 blocos fica in-game."""
    im = Image.new("RGBA", (80, 96), TRANSPARENT)
    dr = ImageDraw.Draw(im)
    pri = PAL_MAP[pri_id]
    pri_d = darken(pri, 0.72)[:3]
    sec = PAL_MAP[sec_id]
    gold = (245, 208, 122)
    wood = (107, 69, 39)
    wood_d = (59, 38, 23)
    stone_t = (165, 168, 172)
    stone_l = (128, 132, 136)
    stone_r = (94, 97, 102)

    # Pedestal isométrico 1x1 bloco na base (chão)
    cx, cy = 40, 78
    top = [(cx, cy - 10), (cx + 22, cy), (cx, cy + 10), (cx - 22, cy)]
    left = [(cx - 22, cy), (cx, cy + 10), (cx, cy + 18), (cx - 22, cy + 8)]
    right = [(cx + 22, cy), (cx, cy + 10), (cx, cy + 18), (cx + 22, cy + 8)]
    dr.polygon(top, fill=stone_t, outline=TINTA[:3])
    dr.polygon(left, fill=stone_l, outline=TINTA[:3])
    dr.polygon(right, fill=stone_r, outline=TINTA[:3])

    # Mastro vertical 2 blocos de altura (y=12..78)
    dr.rectangle([38, 12, 42, 78], fill=wood, outline=TINTA[:3])
    dr.rectangle([39, 13, 40, 77], fill=(154, 106, 60))
    # Ponta dourada
    dr.polygon([(40, 5), (44, 11), (40, 14), (36, 11)], fill=gold, outline=TINTA[:3])

    # Trava inclinada em perspectiva isométrica (saindo para baixo-direita / frente)
    dr.polygon([(24, 24), (56, 14), (56, 18), (24, 28)], fill=wood, outline=TINTA[:3])
    # Pano balançando levemente em perspectiva (2 quads inclinados como Banner.blockymodel)
    cloth_pts = [(27, 27), (53, 19), (55, 62), (42, 57), (29, 70)]
    dr.polygon(cloth_pts, fill=pri, outline=TINTA[:3])
    # Sombra de dobra no lado direito do pano
    dr.polygon([(43, 22), (53, 19), (55, 62), (44, 58)], fill=pri_d)
    # Emblema estilizado no centro do pano (árvore / cruz / torre conforme pid)
    emb = tint_mask(pid, pri_id, sec_id).resize((20, 20), Image.NEAREST)
    # Cola só os pixels da cor secundária
    epx = emb.load()
    ipx = im.load()
    for ey in range(20):
        for ex in range(20):
            c = epx[ex, ey]
            if c[3] == 255 and c[:3] == sec:
                # Skew isométrico leve
                ix = 31 + ex
                iy = 34 + ey - int((ex - 10) * 0.25)
                if 0 <= ix < 80 and 0 <= iy < 96:
                    ipx[ix, iy] = sec + (255,)
    return im

def draw_building_with_banner(kind, pid, pri_id, sec_id):
    """Cena pixel art 150x110 (depois escalada x2 = 300x220) mostrando o estandarte aplicado na Prefeitura ou Posto de Guarda."""
    W, H = 150, 110
    im = Image.new("RGBA", (W, H), (112, 164, 212, 255)) # céu claro
    dr = ImageDraw.Draw(im)
    # Nuvens simples e colina verde ao fundo
    dr.rectangle([0, 74, W, H], fill=(92, 134, 62))
    dr.rectangle([0, 88, W, H], fill=(78, 114, 52))
    dr.rectangle([14, 14, 42, 22], fill=(224, 236, 246))
    dr.rectangle([104, 10, 136, 17], fill=(224, 236, 246))

    stone = (140, 143, 147)
    stone_d = (94, 97, 102)
    stone_l = (185, 188, 190)
    wood = (107, 69, 39)
    wood_l = (154, 106, 60)
    wood_d = (59, 38, 23)
    roof = (156, 67, 50)
    roof_d = (110, 46, 34)
    slate = (62, 74, 87)
    slate_d = (43, 51, 61)
    amber = (255, 178, 58)
    pri = PAL_MAP[pri_id]
    sec = PAL_MAP[sec_id]

    banner_small = draw_vertical_banner_sprite(pid, pri_id, sec_id).resize((16, 32), Image.NEAREST)
    banner_tiny  = draw_vertical_banner_sprite(pid, pri_id, sec_id).resize((12, 24), Image.NEAREST)

    if kind == "town_hall":
        # Caminho de pedra frontal
        dr.polygon([(58, 92), (92, 92), (104, 110), (46, 110)], fill=stone_l, outline=TINTA[:3])
        # Corpo principal da Prefeitura (enxaimel + base de pedra)
        dr.rectangle([26, 48, 124, 92], fill=(196, 154, 94), outline=TINTA[:3])
        dr.rectangle([26, 76, 124, 92], fill=stone, outline=TINTA[:3])
        # Vigas de enxaimel
        for vx in (26, 48, 102, 122):
            dr.rectangle([vx, 48, vx + 3, 76], fill=wood_d)
        # Telhado de duas águas (inclinado)
        dr.polygon([(18, 50), (75, 24), (132, 50)], fill=roof, outline=TINTA[:3])
        dr.polygon([(75, 24), (132, 50), (118, 50), (75, 30)], fill=roof_d)
        # Torre central com sino
        dr.rectangle([60, 18, 90, 48], fill=stone, outline=TINTA[:3])
        dr.polygon([(55, 20), (75, 6), (95, 20)], fill=slate, outline=TINTA[:3])
        dr.rectangle([70, 25, 80, 36], fill=(42, 34, 28), outline=TINTA[:3])
        dr.rectangle([73, 28, 77, 33], fill=UI_GOLD) # sino
        # Porta principal + escadaria
        dr.rectangle([66, 68, 84, 92], fill=wood_d, outline=TINTA[:3])
        dr.rectangle([69, 71, 81, 91], fill=wood)
        # Janelas acesas
        for jx in (34, 108):
            dr.rectangle([jx, 56, jx + 9, 66], fill=amber, outline=TINTA[:3])
            dr.line([(jx+4, 56), (jx+4, 66)], fill=TINTA[:3])
            dr.line([(jx, 61), (jx+9, 61)], fill=TINTA[:3])
        # DOIS ESTANDARTES flanqueando a entrada + um pendurado na torre!
        im.paste(banner_small, (48, 62), banner_small)
        im.paste(banner_small, (86, 62), banner_small)
        im.paste(banner_tiny,  (69, 41), banner_tiny)
    else:
        # Posto de Guarda: torre de pedra com ameias, guarita e paliçada
        dr.rectangle([16, 78, 134, 94], fill=wood, outline=TINTA[:3])
        for px_i in range(18, 134, 8):
            dr.rectangle([px_i, 74, px_i + 5, 94], fill=wood_l, outline=TINTA[:3])
        # Torre de pedra principal
        dr.rectangle([48, 30, 102, 94], fill=stone, outline=TINTA[:3])
        dr.rectangle([82, 30, 102, 94], fill=stone_d)
        # Ameias no topo
        for ax in (44, 58, 72, 86, 98):
            dr.rectangle([ax, 22, ax + 9, 32], fill=stone_l, outline=TINTA[:3])
        # Telhadinho da guarita
        dr.polygon([(52, 22), (75, 10), (98, 22)], fill=slate, outline=TINTA[:3])
        # Janelas de vigia e portão gradeado
        dr.rectangle([62, 42, 68, 52], fill=(28, 32, 38), outline=TINTA[:3])
        dr.rectangle([82, 42, 88, 52], fill=amber, outline=TINTA[:3])
        dr.rectangle([66, 70, 84, 94], fill=(42, 36, 32), outline=TINTA[:3])
        for gx in (70, 75, 80):
            dr.line([(gx, 70), (gx, 94)], fill=stone_l)
        # Estandarte grande no mastro ao lado da torre + estandarte pendurado na fachada
        im.paste(banner_small, (26, 46), banner_small)
        im.paste(banner_small, (106, 46), banner_small)
        im.paste(banner_tiny,  (69, 44), banner_tiny)

    return im.resize((W * 2, H * 2), Image.NEAREST)

def build_banner_mockup():
    W, H = 1240, 780
    im = Image.new("RGBA", (W, H), UI_BG + (255,))
    dr = ImageDraw.Draw(im)

    dr.text((28, 20), "HyColonies — Mockup do Estandarte da Colonia (Blockymodel + Aplicacao nos Predios)", fill=UI_GOLD, font=F_TITLE)
    dr.text((28, 50), "Recomendacao: blockymodel proprio (1x2 blocos, baseado no Banner.blockymodel vanilla) + textura 64x128 RGBA tingida por mascara + Banner_Swing.blockyanim.", fill=UI_MUTED, font=F_SUB)

    # Painel 1 (esquerda): 3 estandartes verticais ampliados x3 (96x192)
    dr.rectangle([28, 84, 470, 410], fill=UI_CARD, outline=UI_BORDER)
    dr.text((44, 96), "1. Estandarte Vertical (3 colonias de exemplo)", fill=UI_BLUE, font=F_HEAD)
    ex_banners = [
        ("tree",  "green", "yellow", "Vila Esmeralda", "tree | green+yellow"),
        ("tower", "red",   "white",  "Porto Rubro",    "tower | red+white"),
        ("sun",   "blue",  "yellow", "Sol Nascente",   "sun | blue+yellow"),
    ]
    for i, (pid, p, s, cname, desc) in enumerate(ex_banners):
        sp = draw_vertical_banner_sprite(pid, p, s).resize((96, 192), Image.NEAREST)
        bx = 52 + i * 136
        dr.rectangle([bx - 6, 128, bx + 102, 336], fill=(20, 27, 38), outline=(44, 58, 76))
        im.paste(sp, (bx, 134), sp)
        dr.text((bx, 344), cname, fill=UI_TEXT, font=F_LABEL)
        dr.text((bx, 362), desc, fill=UI_MUTED, font=F_TINY)

    # Painel 2 (centro-direita): Prévia in-game blockymodel isométrico + esquema UV 64x128
    dr.rectangle([490, 84, W - 28, 410], fill=UI_CARD, outline=UI_BORDER)
    dr.text((506, 96), "2. Previa In-Game (blockymodel 1x2 blocos) e Esquema de Textura 64x128", fill=UI_BLUE, font=F_HEAD)

    iso1 = draw_iso_banner_block("tree", "green", "yellow").resize((160, 192), Image.NEAREST)
    iso2 = draw_iso_banner_block("tower", "red", "white").resize((160, 192), Image.NEAREST)
    dr.rectangle([508, 130, 676, 332], fill=(24, 34, 46), outline=(44, 58, 76))
    im.paste(iso1, (512, 134), iso1)
    dr.text((520, 340), "Blockymodel (1x2 blocos)", fill=UI_TEXT, font=F_LABEL)
    dr.text((520, 358), "Mastro + trava + 2 quads", fill=UI_MUTED, font=F_TINY)

    dr.rectangle([692, 130, 860, 332], fill=(24, 34, 46), outline=(44, 58, 76))
    im.paste(iso2, (696, 134), iso2)
    dr.text((704, 340), "Variante Porto Rubro", fill=UI_TEXT, font=F_LABEL)
    dr.text((704, 358), "Anim: Banner_Swing", fill=UI_MUTED, font=F_TINY)

    # Esquema de textura UV 64x128 (ampliado x1.5 -> 96x192)
    uv_x, uv_y = 886, 134
    dr.rectangle([uv_x, uv_y, uv_x + 96, uv_y + 192], fill=(20, 26, 34), outline=UI_GOLD)
    # Frente do pano (0..40, 0..96 em UV -> 0..60, 0..144)
    dr.rectangle([uv_x + 2, uv_y + 2, uv_x + 60, uv_y + 144], fill=(200, 50, 46), outline=TINTA[:3])
    dr.rectangle([uv_x + 12, uv_y + 26, uv_x + 50, uv_y + 104], fill=(0, 200, 70), outline=TINTA[:3])
    dr.text((uv_x + 6, uv_y + 6), "Pano", fill=(255,255,255), font=F_TINY)
    dr.text((uv_x + 12, uv_y + 56), "Masc.", fill=(10,30,10), font=F_TINY)
    # Mastro / trava / ponteira
    dr.rectangle([uv_x + 64, uv_y + 2, uv_x + 94, uv_y + 96], fill=(107, 69, 39), outline=TINTA[:3])
    dr.text((uv_x + 66, uv_y + 38), "Mastro", fill=UI_TEXT, font=F_TINY)
    dr.rectangle([uv_x + 64, uv_y + 102, uv_x + 94, uv_y + 144], fill=(245, 208, 122), outline=TINTA[:3])
    dr.text((uv_x + 66, uv_y + 116), "Ouro", fill=TINTA[:3], font=F_TINY)
    dr.rectangle([uv_x + 2, uv_y + 148, uv_x + 94, uv_y + 190], fill=(78, 86, 98), outline=TINTA[:3])
    dr.text((uv_x + 8, uv_y + 162), "Base/Ferragem", fill=UI_TEXT, font=F_TINY)

    # Notas técnicas ao lado do UV
    nx = 998
    notes = [
        ("UV 64x128 RGBA", UI_GOLD),
        ("Igual ao vanilla:", UI_TEXT),
        ("Banner_default.png", UI_MUTED),
        ("", UI_MUTED),
        ("Tingimento:", UI_BLUE),
        ("1. Carrega mascara", UI_MUTED),
        ("   Banner_mask_*.png", UI_MUTED),
        ("2. Troca #FF0000 ->", UI_MUTED),
        ("   cor primaria", UI_MUTED),
        ("3. Troca #00FF00 ->", UI_MUTED),
        ("   cor secundaria", UI_MUTED),
        ("4. Mastro/ouro ficam", UI_MUTED),
        ("   inalterados", UI_MUTED),
    ]
    for idx, (nt, nc) in enumerate(notes):
        dr.text((nx, 134 + idx * 16), nt, fill=nc, font=F_TINY)

    # Painel 3 (base): Aplicação na Prefeitura e no Posto de Guarda
    dr.rectangle([28, 428, W - 28, H - 24], fill=UI_CARD, outline=UI_BORDER)
    dr.text((44, 440), "3. Aplicacao nos Predios: Prefeitura (entrada + torre central) e Posto de Guarda (flancos + fachada)", fill=UI_BLUE, font=F_HEAD)

    sc_th = draw_building_with_banner("town_hall", "tree", "green", "yellow").resize((270, 198), Image.NEAREST)
    sc_gp = draw_building_with_banner("guard_post", "tower", "red", "white").resize((270, 198), Image.NEAREST)

    # Prefeitura à esquerda
    dr.rectangle([44, 474, 322, 680], fill=(16, 22, 30), outline=UI_BORDER)
    im.paste(sc_th, (48, 478), sc_th)
    dr.text((336, 480), "Prefeitura (Nv 4)", fill=UI_GOLD, font=F_HEAD)
    dr.text((336, 499), "Vila Esmeralda", fill=UI_TEXT, font=F_LABEL)
    for idx, line in enumerate([
        "- 2 estandartes flanqueando a porta principal",
        "- 1 estandarte pendurado na torre do sino",
        "- Posicao no blueprint: slots dedicados de",
        "  bloco BANNER (VariantRotation: NESW)",
        "- Identifica a colonia a distancia na",
        "  visao aerea da City Cane",
    ]):
        dr.text((336, 524 + idx * 20), line, fill=UI_TEXT if idx < 2 else UI_MUTED, font=F_SMALL)

    # Posto de Guarda à direita
    dr.rectangle([636, 474, 914, 680], fill=(16, 22, 30), outline=UI_BORDER)
    im.paste(sc_gp, (640, 478), sc_gp)
    dr.text((928, 480), "Posto de Guarda", fill=UI_GOLD, font=F_HEAD)
    dr.text((928, 499), "Porto Rubro", fill=UI_TEXT, font=F_LABEL)
    for idx, line in enumerate([
        "- Estandartes nas laterais da palicada",
        "- Bandeira menor na fachada da torre",
        "- Marca visual de fronteira e territorio",
        "  protegido pela colonia",
        "- Suporta rotacao NESW conforme",
        "  orientacao do posto no mapa",
    ]):
        dr.text((928, 524 + idx * 20), line, fill=UI_TEXT if idx < 2 else UI_MUTED, font=F_SMALL)

    im.save(os.path.join(OUT, "mockup_estandarte.png"))

build_banner_mockup()

# ==============================================================================
# 2. MOCKUP DA TELA DE PLANTA DA CIDADE (estilo HyColonies .ui)
# ==============================================================================
def build_city_plan_mockup():
    W, H = 1120, 720
    im = Image.new("RGBA", (W, H), (10, 14, 20, 255))
    dr = ImageDraw.Draw(im)

    # Janela principal no estilo HyColoniesOverview.ui (#121822)
    wx, wy, ww, wh = 24, 20, W - 48, H - 40
    dr.rectangle([wx, wy, wx + ww, wy + wh], fill=UI_BG, outline=UI_BORDER, width=2)

    # Cabeçalho com Emblema + Nome da Colônia + Resumo
    dr.rectangle([wx + 16, wy + 16, wx + ww - 16, wy + 92], fill=UI_CARD, outline=UI_BORDER)
    emb = tint_mask("tree", "green", "yellow").resize((56, 56), Image.NEAREST)
    im.paste(emb, (wx + 28, wy + 26), emb)
    # Faixa vertical da cor da colônia
    dr.rectangle([wx + 16, wy + 16, wx + 22, wy + 92], fill=PAL_MAP["green"])
    dr.text((wx + 96, wy + 24), "Planta da Colonia — Vila Esmeralda", fill=UI_GOLD, font=F_TITLE)
    dr.text((wx + 96, wy + 56), "Dia 18  |  Estilo: Emerald Wilds  |  Cor: Verde (#3E8E41)  |  Emblema: Arvore Kweebec  |  14 Colonos  |  9 Predios", fill=UI_TEXT, font=F_SMALL)

    # Botões de ação no canto direito do cabeçalho (estilo Common.ui)
    for bx, btxt in [(wx + ww - 270, "Centralizar"), (wx + ww - 140, "Fechar")]:
        dr.rectangle([bx, wy + 34, bx + 114, wy + 70], fill=(44, 62, 86), outline=(122, 156, 198), width=2)
        dr.text((bx + 18, wy + 45), btxt, fill=UI_TEXT, font=F_LABEL)

    # Área do mapa (vista de cima pixel art 360x270 escalada x2 = 720x540)
    MW, MH = 360, 270
    mp = Image.new("RGBA", (MW, MH), (86, 126, 60, 255))
    md = ImageDraw.Draw(mp)

    # Textura de terreno (grama, clareiras, floresta ao redor)
    for gy in range(0, MH, 12):
        for gx in range(0, MW, 12):
            if (gx * 7 + gy * 13) % 5 == 0:
                md.rectangle([gx, gy, gx + 11, gy + 11], fill=(80, 118, 56))
            elif (gx * 3 + gy * 11) % 7 == 0:
                md.rectangle([gx, gy, gx + 11, gy + 11], fill=(94, 134, 64))

    # Rio azul cortando o canto direito-inferior
    river_pts = [(270, 0), (305, 0), (295, 90), (330, 190), (360, 240), (360, 270), (315, 270), (288, 195), (255, 95)]
    md.polygon(river_pts, fill=(56, 124, 168))
    # Margem de areia/pedra
    md.line([(270, 0), (255, 95), (288, 195), (315, 270)], fill=(176, 162, 122), width=3)
    md.line([(305, 0), (295, 90), (330, 190), (360, 240)], fill=(176, 162, 122), width=3)

    # Árvores da floresta ao redor (fora da fronteira)
    trees = [(20, 24), (42, 18), (18, 56), (32, 238), (58, 252), (336, 26), (344, 62), (340, 120), (22, 190), (14, 130)]
    for tx, ty in trees:
        md.ellipse([tx-9, ty-9, tx+9, ty+9], fill=(54, 84, 34), outline=TINTA[:3])
        md.ellipse([tx-6, ty-7, tx+4, ty+3], fill=(78, 112, 46))

    # Fronteira da colônia (tracejado na cor da colônia: Verde #3E8E41 + branco interno)
    b_rect = [36, 24, 304, 246]
    for x in range(b_rect[0], b_rect[2], 8):
        md.rectangle([x, b_rect[1], min(x+4, b_rect[2]), b_rect[1]+2], fill=PAL_MAP["green"])
        md.rectangle([x, b_rect[3]-2, min(x+4, b_rect[2]), b_rect[3]], fill=PAL_MAP["green"])
    for y in range(b_rect[1], b_rect[3], 8):
        md.rectangle([b_rect[0], y, b_rect[0]+2, min(y+4, b_rect[3])], fill=PAL_MAP["green"])
        md.rectangle([b_rect[2]-2, y, b_rect[2], min(y+4, b_rect[3])], fill=PAL_MAP["green"])

    # Estradas / caminhos de pedra e terra ligando a Prefeitura aos prédios
    md.rectangle([156, 48, 174, 224], fill=(166, 146, 114)) # eixo N-S
    md.rectangle([58, 126, 306, 142], fill=(166, 146, 114)) # eixo L-O
    # Ponte de madeira sobre o rio
    md.rectangle([264, 124, 308, 144], fill=(128, 86, 48), outline=TINTA[:3])
    for px_i in range(268, 306, 6):
        md.line([(px_i, 125), (px_i, 143)], fill=(86, 56, 30))

    # Praça central pavimentada
    md.rectangle([136, 98, 194, 160], fill=(154, 156, 160), outline=(94, 97, 102))

    # Prédios vistos de cima (pegada proporcional + telhado + marcador)
    # (x, y, w, h, roof_col, ridge_col, marker_id, label, level)
    buildings = [
        (142, 104, 46, 46, (156, 67, 50),  (110, 46, 34), "town_hall",   "Prefeitura",  "Nv4"),
        (76,  64,  34, 34, (156, 67, 50),  (110, 46, 34), "house",       "Casa Sul",    "Nv3"),
        (76,  166, 34, 34, (132, 74, 48),  (92, 48, 30),  "house",       "Casa L",      "Nv2"),
        (206, 60,  36, 32, (124, 92, 54),  (84, 60, 34),  "builder_hut", "Construtor",  "Nv3"),
        (56,  110, 56, 42, (198, 166, 64), (116, 138, 52),"farm",        "Fazenda",     "Nv3"),
        (206, 168, 36, 32, (107, 69, 39),  (68, 44, 24),  "lumberjack",  "Lenhador",    "Nv2"),
        (144, 184, 42, 34, (78, 90, 104),  (48, 58, 70),  "warehouse",   "Armazem",     "Nv4"),
        (206, 108, 34, 30, (66, 128, 132), (44, 88, 92),  "courier_hut", "Entregador",  "Nv2"),
        (148, 38,  30, 30, (62, 74, 87),   (43, 51, 61),  "guard_post",  "Guarda N",    "Nv3"),
    ]

    for bx, by, bw, bh, rcol, dcol, mid, blab, blv in buildings:
        # Sombra projetada
        md.rectangle([bx + 3, by + 3, bx + bw + 3, by + bh + 3], fill=(46, 68, 34))
        if mid == "farm":
            # Fazenda: canteiros + pequena casinha
            md.rectangle([bx, by, bx + bw, by + bh], fill=(116, 84, 48), outline=TINTA[:3])
            for fy in range(by + 4, by + bh - 4, 8):
                md.rectangle([bx + 4, fy, bx + bw - 18, fy + 4], fill=(208, 178, 66))
            md.rectangle([bx + bw - 16, by + 4, bx + bw - 3, by + bh - 4], fill=(156, 67, 50), outline=TINTA[:3])
        else:
            # Telhado duas águas visto de cima (metade clara, metade sombreada, cumeeira)
            md.rectangle([bx, by, bx + bw, by + bh], fill=rcol, outline=TINTA[:3])
            md.rectangle([bx + bw // 2, by + 1, bx + bw - 1, by + bh - 1], fill=dcol)
            md.line([(bx + bw // 2, by), (bx + bw // 2, by + bh)], fill=TINTA[:3])
        # Borda de seleção sutil da cor da colônia na Prefeitura
        if mid == "town_hall":
            md.rectangle([bx - 2, by - 2, bx + bw + 2, by + bh + 2], outline=UI_GOLD)

    # Escala o mapa x2 com NEAREST para 720x540
    mp_big = mp.resize((MW * 2, MH * 2), Image.NEAREST)
    mx, my = wx + 16, wy + 106
    im.paste(mp_big, (mx, my))
    dr.rectangle([mx, my, mx + MW * 2, my + MH * 2], outline=UI_BORDER, width=2)

    # Cola os marcadores 24x24 nítidos e labels sobre o mapa ampliado
    for bx, by, bw, bh, _, _, mid, blab, blv in buildings:
        cx_m = mx + (bx + bw // 2) * 2
        cy_m = my + (by + bh // 2) * 2
        pin = load_marker("colony_center" if mid == "town_hall" else mid, 24)
        im.paste(pin, (cx_m - 12, cy_m - 12), pin)
        # Tag compacta abaixo do marcador
        tag = f"{blab} ({blv})"
        tw = len(tag) * 6 + 8
        dr.rectangle([cx_m - tw // 2, cy_m + 14, cx_m + tw // 2, cy_m + 29], fill=(16, 22, 30, 230), outline=UI_BORDER)
        dr.text((cx_m - tw // 2 + 4, cy_m + 16), tag, fill=UI_GOLD if mid == "town_hall" else UI_TEXT, font=F_TINY)

    # Rosa dos ventos e escala no canto do mapa
    dr.rectangle([mx + 12, my + 12, mx + 64, my + 40], fill=(18, 24, 34, 225), outline=UI_BORDER)
    dr.text((mx + 22, my + 19), "N  ^", fill=UI_GOLD, font=F_LABEL)
    dr.rectangle([mx + 12, my + MH*2 - 36, mx + 178, my + MH*2 - 12], fill=(18, 24, 34, 225), outline=UI_BORDER)
    dr.text((mx + 20, my + MH*2 - 30), "Limite da colonia (Verde)", fill=PAL_MAP["light_green"], font=F_TINY)

    # Painel lateral direito: Legenda + Filtros
    lx = mx + MW * 2 + 16
    lw = wx + ww - 16 - lx
    dr.rectangle([lx, my, lx + lw, my + MH * 2], fill=UI_CARD, outline=UI_BORDER)
    dr.text((lx + 14, my + 14), "Legenda da Planta", fill=UI_GOLD, font=F_HEAD)
    dr.line([(lx + 14, my + 38), (lx + lw - 14, my + 38)], fill=UI_BORDER)

    legend_items = [
        ("colony_center", "Centro / Emblema",  "1"),
        ("town_hall",     "Prefeitura",        "1 (Nv4)"),
        ("house",         "Casa",              "2 (Nv2-3)"),
        ("builder_hut",   "Cab. Construtor",   "1 (Nv3)"),
        ("farm",          "Fazenda",           "1 (Nv3)"),
        ("lumberjack",    "Acamp. Lenhador",   "1 (Nv2)"),
        ("warehouse",     "Armazem",           "1 (Nv4)"),
        ("courier_hut",   "Cab. Entregador",   "1 (Nv2)"),
        ("guard_post",    "Posto de Guarda",   "1 (Nv3)"),
    ]
    for i, (mid, lname, lcnt) in enumerate(legend_items):
        iy = my + 48 + i * 38
        pin = load_marker(mid, 24)
        im.paste(pin, (lx + 14, iy), pin)
        dr.text((lx + 46, iy + 2), lname, fill=UI_TEXT, font=F_LABEL)
        dr.text((lx + 46, iy + 16), f"Qtd: {lcnt}", fill=UI_MUTED, font=F_TINY)

    # Caixa de filtros/camadas na parte inferior da legenda
    fy = my + 402
    dr.line([(lx + 14, fy), (lx + lw - 14, fy)], fill=UI_BORDER)
    dr.text((lx + 14, fy + 10), "Camadas do Mapa", fill=UI_BLUE, font=F_LABEL)
    for j, (chk, lbl) in enumerate([("[x]", "Limites da colonia"), ("[x]", "Icones de predios"), ("[x]", "Nivel dos predios"), ("[ ]", "Rotas de entregador")]):
        dr.text((lx + 16, fy + 34 + j * 22), f"{chk}  {lbl}", fill=UI_TEXT if chk == "[x]" else UI_MUTED, font=F_SMALL)

    im.save(os.path.join(OUT, "mockup_planta_cidade.png"))

build_city_plan_mockup()

# ==============================================================================
# 3. MOCKUP DO NOME DO COLONO COLORIDO (sobre a cabeça + lista de colonos)
# ==============================================================================
def draw_kweebec_sprite(hat_col, tunic_col):
    """Sprite pixel art 24x32 de um colono Kweebec simplificado no estilo Hytale."""
    im = Image.new("RGBA", (24, 32), TRANSPARENT)
    dr = ImageDraw.Draw(im)
    bark = (119, 96, 58)
    bark_d = (78, 60, 34)
    leaf = (94, 110, 42)
    leaf_l = (138, 154, 62)
    eye = (255, 196, 62)

    # Folhagem/chapéu na cabeça
    dr.rectangle([5, 3, 18, 9], fill=hat_col, outline=TINTA[:3])
    dr.rectangle([7, 1, 16, 4], fill=leaf_l, outline=TINTA[:3])
    # Cabeça de madeira Kweebec
    dr.rectangle([6, 9, 17, 18], fill=bark, outline=TINTA[:3])
    dr.rectangle([8, 12, 10, 14], fill=eye)
    dr.rectangle([13, 12, 15, 14], fill=eye)
    # Túnica / profissão
    dr.rectangle([5, 18, 18, 27], fill=tunic_col, outline=TINTA[:3])
    dr.rectangle([3, 19, 5, 25], fill=bark_d, outline=TINTA[:3])
    dr.rectangle([18, 19, 20, 25], fill=bark_d, outline=TINTA[:3])
    # Pernas
    dr.rectangle([7, 27, 10, 31], fill=bark_d, outline=TINTA[:3])
    dr.rectangle([13, 27, 16, 31], fill=bark_d, outline=TINTA[:3])
    return im

def contrast_display_color(cid):
    """Regra de legibilidade sobre fundo escuro: se a cor for muito escura (ex: black), aplica borda/clareamento."""
    rgb = PAL_MAP[cid]
    lum = 0.299 * rgb[0] + 0.587 * rgb[1] + 0.114 * rgb[2]
    if lum < 60:
        return (160, 168, 180)  # cinza claro legível com badge preto
    return rgb

def build_colonist_name_mockup():
    W, H = 1220, 620
    im = Image.new("RGBA", (W, H), UI_BG + (255,))
    dr = ImageDraw.Draw(im)

    dr.text((28, 20), "HyColonies — Nome do Colono Colorido com a Cor da Colonia", fill=UI_GOLD, font=F_TITLE)
    dr.text((28, 50), "Identidade visual da colonia sobre a cabeca (in-world nameplate) e na lista de colonos (HyColoniesColonistList.ui).", fill=UI_MUTED, font=F_SUB)

    # --- ESQUERDA: In-world nameplates ---
    lx, ly, lw, lh = 28, 86, 560, 506
    dr.rectangle([lx, ly, lx + lw, ly + lh], fill=UI_CARD, outline=UI_BORDER)
    dr.text((lx + 16, ly + 12), "1. Sobre a Cabeca (No Mundo / Nameplate)", fill=UI_BLUE, font=F_HEAD)

    # Cena in-world pixel art (gramado, céu, muro de pedra ao fundo)
    sx, sy, sw, sh = lx + 16, ly + 44, lw - 32, 340
    dr.rectangle([sx, sy, sx + sw, sy + 160], fill=(104, 154, 204)) # céu
    dr.rectangle([sx, sy + 160, sx + sw, sy + sh], fill=(88, 128, 58)) # grama
    dr.rectangle([sx, sy + 138, sx + sw, sy + 178], fill=(122, 126, 132), outline=TINTA[:3]) # mureta ao fundo
    # Silhueta de casa no fundo esquerdo
    dr.rectangle([sx + 24, sy + 86, sx + 124, sy + 160], fill=(142, 104, 66), outline=TINTA[:3])
    dr.polygon([(sx + 14, sy + 90), (sx + 74, sy + 46), (sx + 134, sy + 90)], fill=(156, 67, 50), outline=TINTA[:3])
    # Silhueta de torre no fundo direito
    dr.rectangle([sx + 390, sy + 56, sx + 480, sy + 160], fill=(128, 132, 138), outline=TINTA[:3])
    dr.polygon([(sx + 382, sy + 58), (sx + 435, sy + 24), (sx + 488, sy + 58)], fill=(62, 74, 87), outline=TINTA[:3])

    # 3 colonos com nameplates flutuantes
    npcs = [
        (sx + 92,  sy + 210, "Bram",  "Construtor (Nv 3)", "Vila Esmeralda", "tree",  "green",  "yellow", (196, 154, 94), (107, 69, 39)),
        (sx + 264, sy + 225, "Lina",  "Fazendeira (Nv 2)", "Vila Esmeralda", "tree",  "green",  "yellow", (138, 154, 62), (76, 122, 54)),
        (sx + 430, sy + 210, "Toren", "Guarda (Nv 4)",     "Porto Rubro",    "tower", "red",    "white",  (110, 120, 132),(168, 46, 42)),
    ]
    for cx, cy, cname, crole, ccol_name, pid, pri, sec, hcol, tcol in npcs:
        # Sombra no chão
        dr.ellipse([cx - 26, cy + 84, cx + 26, cy + 100], fill=(56, 86, 38))
        # Sprite Kweebec escalado x3 (72x96)
        sp = draw_kweebec_sprite(hcol, tcol).resize((72, 96), Image.NEAREST)
        im.paste(sp, (cx - 36, cy), sp)

        # Nameplate sobre a cabeça: fundo escuro translúcido + barra lateral cor da colônia + mini emblema + nome colorido
        pw, ph = 152, 44
        px0, py0 = cx - pw // 2, cy - 58
        dr.rectangle([px0, py0, px0 + pw, py0 + ph], fill=(14, 19, 27), outline=PAL_MAP[pri], width=2)
        dr.rectangle([px0, py0, px0 + 5, py0 + ph], fill=PAL_MAP[pri])
        mini = tint_mask(pid, pri, sec).resize((18, 18), Image.NEAREST)
        im.paste(mini, (px0 + 10, py0 + 6), mini)
        # Nome na cor da colônia (com sombra 1px preta para nitidez)
        disp_col = lighten(PAL_MAP[pri], 1.25)[:3] if pri in ("blue", "purple", "red", "green") else contrast_display_color(pri)
        dr.text((px0 + 34, py0 + 7), cname, fill=(10, 12, 16), font=F_HEAD)
        dr.text((px0 + 33, py0 + 6), cname, fill=disp_col, font=F_HEAD)
        dr.text((px0 + 10, py0 + 27), crole, fill=UI_MUTED, font=F_TINY)

    # Notas de legibilidade no rodapé do painel esquerdo
    dr.text((lx + 16, ly + 402), "Regras de legibilidade para todas as 16 cores:", fill=UI_GOLD, font=F_LABEL)
    for idx, line in enumerate([
        "- Fundo do nameplate sempre escuro (#0E131B, 85% opaco) + contorno fino na cor da colonia.",
        "- Cores escuras (black #23252A, blue #2F55B8): aplicar clareamento +25% no texto do nome",
        "  mantendo a barra lateral e o emblema no hex original.",
        "- Formato sugerido: [mini-emblema] Nome (cor da colonia)  /  Profissao (cinza claro).",
    ]):
        dr.text((lx + 16, ly + 422 + idx * 18), line, fill=UI_TEXT if idx == 0 else UI_MUTED, font=F_TINY)

    # --- DIREITA: Lista de Colonos (HyColoniesColonistList.ui) ---
    rx, ry, rw, rh = 606, 86, 586, 506
    dr.rectangle([rx, ry, rx + rw, ry + rh], fill=UI_BG, outline=UI_BORDER, width=2)
    dr.text((rx + 18, ry + 14), "2. Na Lista de Colonos (HyColoniesColonistList.ui)", fill=UI_BLUE, font=F_HEAD)

    # Cabeçalho fiel ao .ui existente
    dr.text((rx + 180, ry + 44), "Colonos da Colonia", fill=UI_GOLD, font=F_HEAD)
    dr.text((rx + 122, ry + 66), "Dia 18 | Colonos: 14 | Teto de Skill: Nv 10", fill=UI_TEXT, font=F_SMALL)

    rows = [
        ("Bram",   "Construtor", "Nv 3 | Media: 3.4 | Fel: 8.2 | Sac: 18/20", "tree",   "green",  "yellow"),
        ("Lina",   "Fazendeira", "Nv 2 | Media: 2.6 | Fel: 7.9 | Sac: 19/20", "tree",   "green",  "yellow"),
        ("Doran",  "Lenhador",   "Nv 2 | Media: 2.1 | Fel: 7.5 | Sac: 16/20", "tree",   "green",  "yellow"),
        ("Toren",  "Guarda",     "Nv 4 | Media: 4.1 | Fel: 8.0 | Sac: 17/20", "tower",  "red",    "white"),
        ("Mila",   "Entregadora","Nv 2 | Media: 2.8 | Fel: 8.6 | Sac: 20/20", "sun",    "blue",   "yellow"),
        ("Kael",   "Ferreiro",   "Nv 3 | Media: 3.0 | Fel: 7.2 | Sac: 15/20", "cross",  "black",  "orange"),
    ]
    for i, (rname, rrole, rstats, pid, pri, sec) in enumerate(rows):
        cy = ry + 96 + i * 64
        dr.rectangle([rx + 18, cy, rx + rw - 18, cy + 56], fill=UI_CARD, outline=(42, 54, 72))
        # Barra de cor da colônia na borda esquerda do card (5 px)
        dr.rectangle([rx + 18, cy, rx + 23, cy + 56], fill=PAL_MAP[pri])
        # Mini emblema 24x24
        mini = tint_mask(pid, pri, sec).resize((28, 28), Image.NEAREST)
        im.paste(mini, (rx + 32, cy + 14), mini)

        # Nome colorido + profissão
        disp_col = lighten(PAL_MAP[pri], 1.25)[:3] if pri in ("blue", "purple", "red", "green") else contrast_display_color(pri)
        dr.text((rx + 70, cy + 10), rname, fill=disp_col, font=F_HEAD)
        name_w = len(rname) * 10 + 12
        dr.text((rx + 70 + name_w, cy + 12), f"— {rrole}", fill=UI_TEXT, font=F_LABEL)
        dr.text((rx + 70, cy + 32), rstats, fill=UI_MUTED, font=F_TINY)

        # Botão Inspecionar (fiel ao HyColoniesColonistRow.ui)
        bx = rx + rw - 134
        dr.rectangle([bx, cy + 10, bx + 104, cy + 44], fill=(44, 62, 86), outline=(122, 156, 198))
        dr.text((bx + 16, cy + 20), "Inspecionar", fill=UI_TEXT, font=F_SMALL)

    im.save(os.path.join(OUT, "mockup_nome_colono.png"))

build_colonist_name_mockup()

# ==============================================================================
# 4. FOLHA DE CONTATO RESUMIDA (/workspace/hycolonies/docs/art/flags/resumo.png)
# ==============================================================================
def build_summary_sheet():
    W, H = 1600, 1180
    im = Image.new("RGBA", (W, H), UI_BG + (255,))
    dr = ImageDraw.Draw(im)

    dr.text((30, 18), "HyColonies — Resumo Visual: Emblemas, Estandartes, Marcadores e Mapa da Colonia", fill=UI_GOLD, font=load_font(26, True))
    dr.text((30, 52), "12 padroes de emblema (mascara 2-cores 32/64px)  |  16 cores oficiais  |  Estandarte blockymodel  |  9 marcadores de mapa  |  Planta da cidade  |  Nome colorido", fill=UI_MUTED, font=F_SUB)

    # Carrega as 4 entregas e encaixa em grade 2x2 limpa com títulos
    imgs = [
        ("1. Emblemas (12 padroes + 16 cores)", "emblemas_exemplos.png",  (30,  86, 760, 470)),
        ("2. Estandarte (Blockymodel + Predios)","mockup_estandarte.png", (810, 86, 760, 470)),
        ("3. Planta da Cidade + Marcadores",     "mockup_planta_cidade.png", (30,  582, 760, 470)),
        ("4. Nome do Colono Colorido (Mundo + Lista)","mockup_nome_colono.png",(810, 582, 760, 470)),
    ]
    for title, fname, (x, y, bw, bh) in imgs:
        dr.rectangle([x, y, x + bw, y + bh], fill=UI_CARD, outline=UI_BORDER, width=2)
        dr.text((x + 12, y + 8), title, fill=UI_BLUE, font=F_HEAD)
        src = Image.open(os.path.join(OUT, fname)).convert("RGBA")
        # Fit preservando proporção
        avail_w, avail_h = bw - 16, bh - 40
        scale = min(avail_w / src.width, avail_h / src.height)
        nw, nh = int(src.width * scale), int(src.height * scale)
        thumb = src.resize((nw, nh), Image.LANCZOS)
        ox = x + 8 + (avail_w - nw) // 2
        oy = y + 34 + (avail_h - nh) // 2
        im.paste(thumb, (ox, oy), thumb)

    # Faixa 5 no rodapé: os 9 marcadores de mapa em 32px e pino 24px
    dr.rectangle([30, 1068, W - 30, H - 16], fill=UI_CARD, outline=UI_BORDER, width=2)
    dr.text((44, 1076), "5. Marcadores de Mapa (16 / 24 / 32 px):", fill=UI_BLUE, font=F_HEAD)
    m_list = [
        ("town_hall", "Prefeitura"), ("house", "Casa"), ("builder_hut", "Construtor"),
        ("farm", "Fazenda"), ("lumberjack", "Lenhador"), ("warehouse", "Armazem"),
        ("courier_hut", "Entregador"), ("guard_post", "Guarda"), ("colony_center", "Colonia"),
    ]
    for i, (mid, mlbl) in enumerate(m_list):
        mx0 = 48 + i * 168
        m32 = load_marker(mid, 32)
        m24 = load_marker(mid, 24)
        dr.rectangle([mx0, 1104, mx0 + 38, 1142], fill=(16, 22, 30), outline=UI_BORDER)
        im.paste(m32, (mx0 + 3, 1107), m32)
        dr.rectangle([mx0 + 44, 1108, mx0 + 74, 1138], fill=(92, 130, 62), outline=UI_BORDER)
        im.paste(m24, (mx0 + 47, 1111), m24)
        dr.text((mx0 + 80, 1116), mlbl, fill=UI_TEXT, font=F_SMALL)

    im.save(os.path.join(OUT, "resumo.png"))

build_summary_sheet()
print("Mockups e resumo.png gerados com sucesso!")
