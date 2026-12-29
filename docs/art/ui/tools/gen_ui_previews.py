#!/usr/bin/env python3
"""
Gera a folha de contato dos assets finais e 3 previas das telas restilizadas
(Prefeitura, Log de Eventos e Lista de Predios) usando os PNGs REAIS de:
  /workspace/hycolonies/src/main/resources/Common/UI/Custom/HyColonies/
Saida em: /workspace/hycolonies/docs/art/ui/previews/
"""
import os
from PIL import Image, ImageDraw, ImageFont

ASSETS = "/workspace/hycolonies/src/main/resources/Common/UI/Custom/HyColonies"
OUT = "/workspace/hycolonies/docs/art/ui/previews"
os.makedirs(OUT, exist_ok=True)

F_TITLE = "/usr/share/fonts/truetype/sand-box/google/Solway/Solway-ExtraBold.ttf"
F_BOLD = "/usr/share/fonts/truetype/sand-box/google/Barlow Semi Condensed/BarlowSemiCondensed-Bold.ttf"
F_MED = "/usr/share/fonts/truetype/sand-box/google/Barlow Semi Condensed/BarlowSemiCondensed-Medium.ttf"

_FC = {}
def fnt(path, size):
    k = (path, size)
    if k not in _FC:
        _FC[k] = ImageFont.truetype(path, size)
    return _FC[k]

def load_asset(rel):
    return Image.open(os.path.join(ASSETS, rel)).convert("RGBA")

def nine_slice(img, target_w, target_h, bx, by):
    """Aplica 9-slice real usando NEAREST (pixel art nitido)."""
    sw, sh = img.size
    out = Image.new("RGBA", (target_w, target_h), (0, 0, 0, 0))
    mw_src = max(1, sw - 2 * bx)
    mh_src = max(1, sh - 2 * by)
    mw_dst = max(0, target_w - 2 * bx)
    mh_dst = max(0, target_h - 2 * by)

    def paste_part(sx0, sy0, sx1, sy1, dx0, dy0, dw, dh):
        if dw <= 0 or dh <= 0 or sx1 <= sx0 or sy1 <= sy0:
            return
        crop = img.crop((sx0, sy0, sx1, sy1))
        if crop.size != (dw, dh):
            crop = crop.resize((dw, dh), Image.Resampling.NEAREST)
        out.paste(crop, (dx0, dy0), crop)

    if by == 0:
        # 3-slice horizontal
        paste_part(0, 0, bx, sh, 0, 0, bx, target_h)
        paste_part(bx, 0, sw - bx, sh, bx, 0, mw_dst, target_h)
        paste_part(sw - bx, 0, sw, sh, target_w - bx, 0, bx, target_h)
        return out

    # 9 partes
    paste_part(0, 0, bx, by, 0, 0, bx, by)
    paste_part(bx, 0, sw - bx, by, bx, 0, mw_dst, by)
    paste_part(sw - bx, 0, sw, by, target_w - bx, 0, bx, by)

    paste_part(0, by, bx, sh - by, 0, by, bx, mh_dst)
    paste_part(bx, by, sw - bx, sh - by, bx, by, mw_dst, mh_dst)
    paste_part(sw - bx, by, sw, sh - by, target_w - bx, by, bx, mh_dst)

    paste_part(0, sh - by, bx, sh, 0, target_h - by, bx, by)
    paste_part(bx, sh - by, sw - bx, sh, bx, target_h - by, mw_dst, by)
    paste_part(sw - bx, sh - by, sw, sh, target_w - bx, target_h - by, bx, by)
    return out

def draw_9s(canvas, rel, x, y, w, h, bx, by):
    im = nine_slice(load_asset(rel), w, h, bx, by)
    canvas.alpha_composite(im, (x, y))

def draw_btn(canvas, rel, x, y, w, h, label, text_col="#f7fafd", size=14):
    draw_9s(canvas, rel, x, y, w, h, 8, 8)
    d = ImageDraw.Draw(canvas)
    f = fnt(F_BOLD, size)
    bbox = d.textbbox((0, 0), label, font=f)
    tw, th = bbox[2] - bbox[0], bbox[3] - bbox[1]
    d.text((x + (w - tw) // 2, y + (h - th) // 2 - 2), label, font=f, fill=text_col)

def make_backdrop(w, h):
    """Fundo escuro atmosferico simulando o jogo atras da janela."""
    bg = Image.new("RGBA", (w, h), (10, 14, 21, 255))
    d = ImageDraw.Draw(bg)
    # Silhueta sutil de colinas e arvores ao fundo
    for i in range(h):
        c = 12 + int(10 * (i / h))
        d.line([(0, i), (w, i)], fill=(c, c + 5, c + 12, 255))
    d.polygon([(0, h), (0, int(h*0.72)), (int(w*0.22), int(h*0.56)), (int(w*0.48), int(h*0.70)),
               (int(w*0.75), int(h*0.52)), (w, int(h*0.66)), (w, h)], fill=(17, 25, 32, 255))
    # Vinheta escura
    overlay = Image.new("RGBA", (w, h), (6, 9, 14, 140))
    bg.alpha_composite(overlay)
    return bg

# =========================================================================
# 1. FOLHA DE CONTATO DE TODOS OS ASSETS REAIS
# =========================================================================
def build_contact_sheet():
    W, H = 1600, 1140
    img = Image.new("RGBA", (W, H), (14, 18, 25, 255))
    d = ImageDraw.Draw(img)

    # Cabecalho da folha
    draw_9s(img, "HeaderBg.png", 20, 16, W - 40, 56, 32, 0)
    d.text((40, 26), "HYCOLONIES — FOLHA DE CONTATO DE ASSETS FINAIS (DIRECAO B)", font=fnt(F_TITLE, 22), fill="#f5d07a")
    d.text((40, 51), "PNGs reais em Common/UI/Custom/HyColonies/ · Pixel art nitido (0 pixels semitransparentes, 9-slice conferido)", font=fnt(F_MED, 13), fill="#c4d1e0")

    # Secao 1: Paineis, Headers, Cards, Ornamentos, Inputs, Barras, Scrollbar
    y = 90
    d.text((28, y), "1. MOLDURAS 9-SLICE, CARDS, ORNAMENTOS E CONTROLES", font=fnt(F_BOLD, 15), fill="#f5d07a")
    y += 26

    # PanelBg esticado
    draw_9s(img, "PanelBg.png", 28, y, 260, 150, 24, 24)
    d.text((52, y + 58), "PanelBg.png", font=fnt(F_BOLD, 15), fill="#f5d07a")
    d.text((52, y + 80), "64x64 · Border: 24", font=fnt(F_MED, 13), fill="#8e9fb3")

    # Ornamentos
    dt = load_asset("DecorTop.png")
    db = load_asset("DecorBottom.png")
    img.alpha_composite(dt, (28 + 50, y - 6))
    img.alpha_composite(db, (28 + 50, y + 144))

    # HeaderBg
    draw_9s(img, "HeaderBg.png", 310, y, 280, 56, 32, 0)
    d.text((330, y + 18), "HeaderBg.png (HBorder: 32)", font=fnt(F_BOLD, 14), fill="#f5d07a")

    # Cards
    draw_9s(img, "CardBg.png", 310, y + 72, 134, 78, 8, 8)
    d.text((324, y + 94), "CardBg.png", font=fnt(F_BOLD, 13), fill="#f2f5f9")
    d.text((324, y + 114), "Border: 8", font=fnt(F_MED, 12), fill="#8e9fb3")

    draw_9s(img, "CardHoverBg.png", 456, y + 72, 134, 78, 8, 8)
    d.text((466, y + 94), "CardHoverBg", font=fnt(F_BOLD, 13), fill="#f5d07a")
    d.text((466, y + 114), "Border: 8", font=fnt(F_MED, 12), fill="#c4d1e0")

    # Input + Focus + Tooltip + Separator
    draw_9s(img, "InputBg.png", 614, y, 210, 34, 6, 6)
    d.text((626, y + 8), "InputBg.png (Buscar...)", font=fnt(F_MED, 13), fill="#8e9fb3")
    draw_9s(img, "InputFocusBg.png", 614, y + 44, 210, 34, 6, 6)
    d.text((626, y + 52), "InputFocusBg.png", font=fnt(F_MED, 13), fill="#f2f5f9")
    draw_9s(img, "TooltipBg.png", 614, y + 88, 210, 42, 6, 6)
    d.text((626, y + 100), "TooltipBg.png (Border: 6)", font=fnt(F_MED, 13), fill="#f5d07a")
    draw_9s(img, "Separator.png", 614, y + 142, 210, 4, 8, 0)

    # Barras de progresso (4 cores)
    bx = 850
    for idx, (lbl, fill_png, pct) in enumerate([
        ("BarFill (Ok)", "BarFill.png", 0.85),
        ("BarFillGold", "BarFillGold.png", 0.68),
        ("BarFillInfo", "BarFillInfo.png", 0.92),
        ("BarFillDanger", "BarFillDanger.png", 0.35),
    ]):
        by_pos = y + idx * 36
        d.text((bx, by_pos), lbl, font=fnt(F_MED, 12), fill="#c4d1e0")
        draw_9s(img, "BarTrack.png", bx + 105, by_pos + 1, 180, 16, 4, 4)
        draw_9s(img, fill_png, bx + 107, by_pos + 3, int(176 * pct), 12, 4, 4)

    # Scrollbar
    sbx = 1165
    draw_9s(img, "ScrollTrack.png", sbx, y, 12, 148, 4, 4)
    draw_9s(img, "ScrollThumb.png", sbx, y + 10, 12, 48, 4, 4)
    draw_9s(img, "ScrollTrack.png", sbx + 24, y, 12, 148, 4, 4)
    draw_9s(img, "ScrollThumb_Hover.png", sbx + 24, y + 48, 12, 48, 4, 4)
    d.text((sbx - 8, y + 152), "Scroll", font=fnt(F_MED, 11), fill="#8e9fb3")

    # Abas e Chips
    tx = 1230
    d.text((tx, y - 2), "Abas (Border: 6)", font=fnt(F_BOLD, 12), fill="#c4d1e0")
    for idx, (lbl, png, col) in enumerate([
        ("Inativa", "Tab_Inactive.png", "#8e9fb3"),
        ("Hover", "Tab_Hover.png", "#f2f5f9"),
        ("Ativa", "Tab_Active.png", "#f5d07a"),
    ]):
        draw_9s(img, png, tx + idx * 112, y + 18, 106, 34, 6, 6)
        d.text((tx + idx * 112 + 24, y + 26), lbl, font=fnt(F_BOLD, 13), fill=col)

    d.text((tx, y + 66), "Chips de Filtro (Border: 6)", font=fnt(F_BOLD, 12), fill="#c4d1e0")
    for idx, (lbl, png, col) in enumerate([
        ("Obras", "Chip_Inactive.png", "#c4d1e0"),
        ("Hover", "Chip_Hover.png", "#f2f5f9"),
        ("Todos", "Chip_Active.png", "#fff8e8"),
    ]):
        draw_9s(img, png, tx + idx * 112, y + 86, 104, 28, 6, 6)
        d.text((tx + idx * 112 + 28, y + 92), lbl, font=fnt(F_BOLD, 12), fill=col)

    # BtnClose 3 estados
    d.text((tx, y + 124), "BtnClose (32x32)", font=fnt(F_BOLD, 12), fill="#c4d1e0")
    for idx, st in enumerate(["Default", "Hover", "Pressed"]):
        img.alpha_composite(load_asset(f"BtnClose_{st}.png"), (tx + idx * 44, y + 142))

    # Secao 2: Botoes 4x4
    y = 286
    d.text((28, y), "2. BOTOES 9-SLICE (32x32, Border: 8) — 4 VARIANTES x 4 ESTADOS", font=fnt(F_BOLD, 15), fill="#f5d07a")
    y += 26
    states = ["Default", "Hover", "Pressed", "Disabled"]
    variants = [
        ("BtnPrimary", "Primario (Esmeralda)"),
        ("BtnGold", "Nobre (Ouro)"),
        ("BtnSecondary", "Secundario (Ardosia)"),
        ("BtnDanger", "Destrutivo (Telha)"),
    ]
    for r, (prefix, vlabel) in enumerate(variants):
        ry = y + r * 46
        d.text((28, ry + 10), vlabel, font=fnt(F_BOLD, 13), fill="#c4d1e0")
        for c, st in enumerate(states):
            cx = 210 + c * 176
            tc = "#6e7b8c" if st == "Disabled" else ("#fff8e8" if prefix == "BtnGold" else "#f7fafd")
            draw_btn(img, f"{prefix}_{st}.png", cx, ry, 160, 36, f"{st}", text_col=tc, size=14)

    # Secao 3: Icones 32x32 e 64x64
    y = 492
    d.text((28, y), "3. ICONES PIXEL ART — 32x32 (Icons/) e 64x64 (Icons64/)", font=fnt(F_BOLD, 15), fill="#f5d07a")
    y += 28

    groups = [
        ("Predios (8)", [
            "Building_TownHall", "Building_House", "Building_BuilderHut", "Building_Farm",
            "Building_Lumberjack", "Building_Warehouse", "Building_CourierHut", "Building_GuardPost",
        ]),
        ("Eventos do Log (5)", [
            "Event_Build", "Event_Colonist", "Event_Resource", "Event_Alert", "Event_Milestone",
        ]),
        ("Icones Gerais (6)", [
            "Icon_Upgrade", "Icon_Close", "Icon_Filter", "Icon_Colonist", "Icon_Health", "Icon_Mood",
        ]),
    ]
    for gtitle, names in groups:
        d.text((28, y), gtitle, font=fnt(F_BOLD, 13), fill="#8fd3fe")
        y += 22
        for i, name in enumerate(names):
            ix = 28 + i * 190
            draw_9s(img, "CardBg.png", ix, y, 180, 96, 8, 8)
            im64 = load_asset(f"Icons64/{name}.png")
            im32 = load_asset(f"Icons/{name}.png")
            img.alpha_composite(im64, (ix + 12, y + 10))
            img.alpha_composite(im32, (ix + 88, y + 26))
            d.text((ix + 128, y + 32), "64px", font=fnt(F_MED, 11), fill="#8e9fb3")
            d.text((ix + 128, y + 48), "32px", font=fnt(F_MED, 11), fill="#8e9fb3")
            short = name.replace("Building_", "").replace("Event_", "").replace("Icon_", "")
            d.text((ix + 12, y + 76), short, font=fnt(F_BOLD, 12), fill="#f2f5f9")
        y += 110

    # Secao 4: Marcadores de mapa integrados
    d.text((28, y), "4. MARCADORES DE MAPA INTEGRADOS (Markers/ — 32x32)", font=fnt(F_BOLD, 15), fill="#f5d07a")
    y += 24
    markers = sorted(f for f in os.listdir(os.path.join(ASSETS, "Markers")) if f.endswith(".png"))
    for i, mfn in enumerate(markers):
        mx = 28 + i * 168
        draw_9s(img, "CardBg.png", mx, y, 158, 52, 8, 8)
        img.alpha_composite(load_asset(f"Markers/{mfn}"), (mx + 10, y + 10))
        lbl = mfn.replace("marker_", "").replace("_32.png", "")
        d.text((mx + 50, y + 18), lbl, font=fnt(F_MED, 12), fill="#f2f5f9")

    img.save(os.path.join(OUT, "contact_sheet_assets.png"), "PNG")

# =========================================================================
# 2. PREVIA 1 — PREFEITURA (HyColoniesOverview.ui restilizado com PNGs reais)
# =========================================================================
def build_preview_prefeitura():
    W, H = 1280, 760
    img = make_backdrop(W, H)
    d = ImageDraw.Draw(img)

    pw, ph = 780, 620
    px, py = (W - pw) // 2, (H - ph) // 2

    draw_9s(img, "PanelBg.png", px, py, pw, ph, 24, 24)
    img.alpha_composite(load_asset("DecorTop.png"), (px + (pw - 160)//2, py - 6))
    img.alpha_composite(load_asset("DecorBottom.png"), (px + (pw - 160)//2, py + ph - 4))

    ix, iy, iw = px + 20, py + 20, pw - 40
    # Header
    draw_9s(img, "HeaderBg.png", ix, iy, iw, 64, 32, 0)
    img.alpha_composite(load_asset("Icons/Building_TownHall.png"), (ix + 16, iy + 14))
    d.text((ix + 180, iy + 8), "HyColonies — Mundo Vivo de Colonias", font=fnt(F_TITLE, 20), fill="#f5d07a")
    d.text((ix + 150, iy + 36), "Dia 14 | Colonias: 2 | Caravanas: 1 | Tesouro Total: 1.420 HyCoins", font=fnt(F_MED, 13), fill="#c4d1e0")

    # ActionBar
    y = iy + 74
    draw_btn(img, "BtnGold_Default.png", ix, y, 170, 36, "Fundar Aqui", "#fff8e8")
    draw_btn(img, "BtnPrimary_Default.png", ix + 180, y, 145, 36, "Atualizar")
    draw_btn(img, "BtnSecondary_Default.png", ix + 335, y, 145, 36, "+1 Dia", "#d4dfec")
    draw_btn(img, "BtnSecondary_Default.png", ix + 490, y, 145, 36, "+5 Dias", "#d4dfec")

    # BirdEyeBar
    y += 48
    draw_btn(img, "BtnPrimary_Default.png", ix, y, 320, 34, "Visao Aerea: Fundar Colonia")
    d.text((ix + 332, y + 9), "Clique esquerdo no chao funda; clique direito cancela.", font=fnt(F_MED, 12), fill="#8e9fb3")

    # Separator
    y += 44
    draw_9s(img, "Separator.png", ix, y, iw, 4, 8, 0)

    # SectionHeader
    y += 12
    d.text((ix, y), "Assentamentos Registrados", font=fnt(F_BOLD, 15), fill="#f5d07a")
    y += 28

    colonies = [
        ("Vale Verde (Nv 3) · 14 colonos · 12 predios · 980 HyCoins", True),
        ("Porto de Ardosia (Nv 1) · 5 colonos · 4 predios · 440 HyCoins", False),
        ("(Slot livre — funde uma nova colonia)", False),
        ("(Slot livre)", False),
        ("(Slot livre)", False),
    ]
    for idx, (txt, hover) in enumerate(colonies):
        draw_9s(img, "CardHoverBg.png" if hover else "CardBg.png", ix, y, iw, 54, 8, 8)
        d.text((ix + 14, y + 18), txt, font=fnt(F_BOLD if idx < 2 else F_MED, 13), fill="#f2f5f9" if idx < 2 else "#8e9fb3")
        bx = ix + iw - 328
        if idx < 2:
            draw_btn(img, "BtnPrimary_Default.png", bx, y + 10, 100, 34, "Predios")
            draw_btn(img, "BtnSecondary_Default.png", bx + 108, y + 10, 108, 34, "Colonos", "#d4dfec")
            draw_btn(img, "BtnGold_Default.png", bx + 224, y + 10, 92, 34, "Ir", "#fff8e8")
        else:
            draw_btn(img, "BtnPrimary_Disabled.png", bx, y + 10, 100, 34, "Predios", "#6e7b8c")
            draw_btn(img, "BtnSecondary_Disabled.png", bx + 108, y + 10, 108, 34, "Colonos", "#6e7b8c")
            draw_btn(img, "BtnGold_Disabled.png", bx + 224, y + 10, 92, 34, "Ir", "#6e7b8c")
        y += 60

    d.text((ix + 140, py + ph - 38), "Dica: use /hycolonies tp <id> ou clique em 'Ir' para visitar qualquer colonia.", font=fnt(F_MED, 12), fill="#8e9fb3")
    img.save(os.path.join(OUT, "preview_01_prefeitura.png"), "PNG")

# =========================================================================
# 3. PREVIA 2 — LOG DE EVENTOS (HyColoniesEventLog.ui restilizado)
# =========================================================================
def build_preview_log():
    W, H = 1280, 760
    img = make_backdrop(W, H)
    d = ImageDraw.Draw(img)

    pw, ph = 860, 648
    px, py = (W - pw) // 2, (H - ph) // 2
    draw_9s(img, "PanelBg.png", px, py, pw, ph, 24, 24)
    img.alpha_composite(load_asset("DecorTop.png"), (px + (pw - 160)//2, py - 6))
    img.alpha_composite(load_asset("DecorBottom.png"), (px + (pw - 160)//2, py + ph - 4))

    ix, iy, iw = px + 20, py + 20, pw - 40
    draw_9s(img, "HeaderBg.png", ix, iy, iw, 60, 32, 0)
    img.alpha_composite(load_asset("Icons/Event_Milestone.png"), (ix + 16, iy + 12))
    d.text((ix + 225, iy + 6), "Prefeitura - Registro de eventos", font=fnt(F_TITLE, 20), fill="#f5d07a")
    d.text((ix + 275, iy + 34), "Dia 14 · Vale Verde · 48 eventos registrados", font=fnt(F_MED, 13), fill="#c4d1e0")

    y = iy + 70
    draw_btn(img, "BtnSecondary_Default.png", ix, y, 120, 36, "Voltar", "#d4dfec")
    draw_btn(img, "BtnSecondary_Default.png", ix + 132, y, 130, 36, "< Anterior", "#d4dfec")
    draw_btn(img, "BtnSecondary_Default.png", ix + 274, y, 130, 36, "Proxima >", "#d4dfec")
    draw_btn(img, "BtnGold_Default.png", ix + 416, y, 220, 36, "Categoria: Todas", "#fff8e8")
    draw_btn(img, "BtnPrimary_Default.png", ix + 648, y, 130, 36, "Atualizar")

    y += 46
    draw_9s(img, "Separator.png", ix, y, iw, 4, 8, 0)
    y += 10
    d.text((ix + 290, y), "Pagina 1 de 6 · Ordenado do mais recente", font=fnt(F_MED, 12), fill="#8e9fb3")
    y += 24

    events = [
        ("Event_Alert", "[Dia 14 08:14] ALERTA · Cabana do Construtor aguarda 12x Telha de Ardosia no Armazem.", True),
        ("Event_Build", "[Dia 14 08:02] OBRA · Armazem Central alcancou 92% da melhoria Nivel 4.", False),
        ("Event_Resource", "[Dia 14 07:51] RECURSO · Entregador Teo entregou 32x Tabua de Carvalho.", False),
        ("Event_Colonist", "[Dia 14 07:45] COLONO · Nova colona recrutada: Lia (Fazendeira) na Fazenda Sul.", False),
        ("Event_Milestone", "[Dia 14 07:30] MARCO · Bandeira da colonia atualizada (Arvore / Esmeralda e Ouro).", False),
        ("Event_Build", "[Dia 14 07:12] OBRA · Casa em L #2 concluida (Nivel 2) — +2 vagas de moradia.", False),
        ("Event_Resource", "[Dia 14 06:58] RECURSO · Pedido #104 criado pelo Ferreiro (16x Lingote de Ferro).", False),
        ("Event_Colonist", "[Dia 14 06:40] COLONO · Breno subiu Construcao para Nivel 6.", False),
    ]
    for icon, txt, hl in events:
        draw_9s(img, "CardHoverBg.png" if hl else "CardBg.png", ix, y, iw, 42, 8, 8)
        im_ic = load_asset(f"Icons/{icon}.png").resize((24, 24), Image.Resampling.NEAREST)
        img.alpha_composite(im_ic, (ix + 12, y + 9))
        d.text((ix + 46, y + 12), txt, font=fnt(F_BOLD if hl else F_MED, 13), fill="#ffe39c" if hl else "#f2f5f9")
        y += 48

    img.save(os.path.join(OUT, "preview_02_log_eventos.png"), "PNG")

# =========================================================================
# 4. PREVIA 3 — LISTA DE PREDIOS (HyColoniesBuildingList.ui restilizado)
# =========================================================================
def build_preview_predios():
    W, H = 1280, 760
    img = make_backdrop(W, H)
    d = ImageDraw.Draw(img)

    pw, ph = 820, 648
    px, py = (W - pw) // 2, (H - ph) // 2
    draw_9s(img, "PanelBg.png", px, py, pw, ph, 24, 24)
    img.alpha_composite(load_asset("DecorTop.png"), (px + (pw - 160)//2, py - 6))
    img.alpha_composite(load_asset("DecorBottom.png"), (px + (pw - 160)//2, py + ph - 4))

    ix, iy, iw = px + 20, py + 20, pw - 40
    draw_9s(img, "HeaderBg.png", ix, iy, iw, 60, 32, 0)
    img.alpha_composite(load_asset("Icons/Building_House.png"), (ix + 16, iy + 12))
    d.text((ix + 280, iy + 6), "Predios da Colonia", font=fnt(F_TITLE, 20), fill="#f5d07a")
    d.text((ix + 200, iy + 34), "Prefeitura Nv 3/4 | Predios: 12 | Ordens ativas: 2", font=fnt(F_MED, 13), fill="#c4d1e0")

    y = iy + 68
    draw_btn(img, "BtnSecondary_Default.png", ix, y, 110, 34, "Voltar", "#d4dfec")
    draw_btn(img, "BtnSecondary_Default.png", ix + 118, y, 100, 34, "+1 Dia", "#d4dfec")
    draw_btn(img, "BtnSecondary_Default.png", ix + 226, y, 170, 34, "Tipo: Casa", "#d4dfec")
    draw_btn(img, "BtnSecondary_Default.png", ix + 404, y, 160, 34, "Planta: Casa em L", "#d4dfec")
    draw_btn(img, "BtnSecondary_Default.png", ix + 572, y, 96, 34, "Girar 90", "#d4dfec")
    draw_btn(img, "BtnSecondary_Default.png", ix + 676, y, 102, 34, "Espelho: N", "#d4dfec")

    y += 42
    draw_btn(img, "BtnPrimary_Default.png", ix, y, 210, 34, "Pre-visualizar (Nv 4)")
    draw_btn(img, "BtnGold_Default.png", ix + 220, y, 180, 34, "Posicionar Aqui", "#fff8e8")
    draw_btn(img, "BtnDanger_Default.png", ix + 410, y, 160, 34, "Limpar Previa")

    y += 40
    d.text((ix, y), "Local valido para Casa em L (13x13) em X: 142, Z: -38.", font=fnt(F_MED, 12), fill="#8fcb6b")
    y += 22
    draw_9s(img, "Separator.png", ix, y, iw, 4, 8, 0)
    y += 12

    rows = [
        ("Building_TownHall", "Prefeitura — Nv 3/4", "Operacional | Area: 15x15 | Estilo: Medieval | X: 120, Z: -44", False),
        ("Building_BuilderHut", "Cabana do Construtor #1 — Nv 2 -> 3 (68%)", "Em obra | Trabalhador: Breno | Faltam 12 ardosias", True),
        ("Building_Warehouse", "Armazem Central — Nv 3 -> 4 (92%)", "Em obra | Capacidade: 74% | 3 pedidos pendentes", False),
        ("Building_Farm", "Fazenda Sul — Nv 2/4", "Operacional | Trabalhadora: Lia | Producao: 24 trigo/dia", False),
        ("Building_Lumberjack", "Acampamento de Lenhador — Nv 2/4", "Operacional | Trabalhador: Dario | Producao: 36 madeira/dia", False),
        ("Building_CourierHut", "Cabana do Entregador (Posto) — Nv 2/4", "Operacional | Trabalhador: Teo | 3 entregas na fila", False),
    ]
    for ic, title, sub, hl in rows:
        draw_9s(img, "CardHoverBg.png" if hl else "CardBg.png", ix, y, iw, 58, 8, 8)
        img.alpha_composite(load_asset(f"Icons/{ic}.png"), (ix + 12, y + 13))
        d.text((ix + 54, y + 10), title, font=fnt(F_BOLD, 14), fill="#f5d07a" if hl else "#f2f5f9")
        d.text((ix + 54, y + 31), sub, font=fnt(F_MED, 12), fill="#c4d1e0" if hl else "#8e9fb3")
        draw_btn(img, "BtnPrimary_Default.png" if hl else "BtnSecondary_Default.png", ix + iw - 150, y + 12, 136, 34, "Gerenciar", "#f7fafd" if hl else "#d4dfec")
        y += 64

    img.save(os.path.join(OUT, "preview_03_lista_predios.png"), "PNG")

if __name__ == "__main__":
    build_contact_sheet()
    build_preview_prefeitura()
    build_preview_log()
    build_preview_predios()
    print("4 previews geradas em", OUT)
