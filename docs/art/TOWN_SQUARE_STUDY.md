# Estudo de Caso: Town Square (Código Aberto)

Autor: Arteiro · Data: 29/12/2026 (horário de Brasília)
Arquivo estudado: `/workspace/hycolonies-renders/v25_town_square/town_square.json` (55,1 MB, licença código aberto, uso e adaptação liberados pelo Rômulo).
Pranchas de referência:
- `/workspace/hycolonies-renders/v25_town_square/prancha_01_vistas_4_lados.jpg` (4 vistas isométricas)
- `/workspace/hycolonies-renders/v25_town_square/prancha_02_fachadas_e_janelas.jpg` (cortes ortogonais de fachadas e janelas)

---

## 1. Ficha técnica e verificação de blocos

- **Formato:** Prefab Hytale v8 (`blockIdVersion: 11`), âncora `(0, 0, 0)`.
- **Dimensões:** `X[-41..42]` (84) × `Y[0..59]` (60) × `Z[-25..25]` (51).
- **Volume:** 321.300 entradas brutas, **20.317 blocos não-vazios** (ignorando `Empty`), **130 IDs únicos**, 2 entidades.
- **Campos extras nos blocos:**
  - `rotation`: 5.930 blocos (valores 1 a 11; 0 omitido por padrão — segue a convenção nativa do Hytale para direções horizontais, troncos deitados e peças invertidas).
  - `filler`: 1.099 blocos (células secundárias de peças multi-bloco, como portas, móveis largos e flores altas).
  - `support`: 929 blocos (metadado de sustentação estrutural do editor).
- **Blocos de outros mods:** **Nenhum.** Todos os 130 IDs seguem o catálogo vanilla do Hytale 0.8.3. Os 15 nomes começando com `*` (ex.: `*Wood_Village_Wall_Full_State_Definitions_Middle`, `*Wood_Redwood_Roof_Steep_State_Definitions_Corner_Left`) são estados internos automáticos de conexão do motor vanilla. `Rail` e `Halloween_Wagon` (8 blocos) também são assets nativos do jogo base (sem namespace de mod).

### Top 20 blocos mais usados
| Qtd | ID do bloco | Função principal |
|---:|---|---|
| 2.953 | `Rock_Stone_Brick` | Base de pedra, muros, arcos, torre |
| 2.942 | `Soil_Grass` | Terreno ao redor |
| 2.581 | `Rock_Stone_Cobble` | Mescla de textura nas paredes e calçamento |
| 1.392 | `Wood_Redwood_Roof_Steep` | Telhados íngremes vermelhos |
| 1.141 | `Wood_Beech_Trunk` | Estrutura de enxaimel (pilastras e cintas) |
| 1.092 | `Soil_Dirt` | Subsolo e pátio |
| 654 | `Soil_Gravel` (+ 101 `Mossy`) | Calçamento orgânico de caminhos e praça |
| 654 | `Wood_Village_Wall_Full` (soma dos 4 states) | Reboco creme com sarrafos marrons |
| 585 / 476 | `Plant_Grass_Sharp` / `_Tall` | Vegetação de borda em várias alturas |
| 468 | `Furniture_Tavern_Window` | Janelas em todos os andares |
| 428 | `Wood_Redwood_Roof_Hollow` | Beirais e empenas vazadas |
| 422 | `Rock_Stone_Brick_Stairs` | Vergas, peitoris, arcos e escadarias |
| 251 | `Wood_Hardwood_Planks` | Pisos e forros internos |
| 216 | `Wood_Redwood_Roof` | Transições e cumeeiras de telhado |
| 201 | `Wood_Softwood_Planks_Half` | Piso de sacadas e peitoris leves |
| 184 | `Wood_Softwood_Stairs` | Mísulas invertidas sob galerias |
| 175 | `Plant_Vine_Wall` (+ 41 `Jungle`) | Trepadeiras nas paredes de pedra |
| 170 | `Rock_Runic_Teal_Brick` | Telhado cônico da torre (acento de cor) |
| 149 / 145 | `Wood_Goldenwood_Beam` / `_Fence` | Colunas finas e guarda-corpos das galerias |
| 133 / 131 | `Rock_Sandstone_Red_Brick_Wall` / `Rock_Stone_Brick_Wall` | Pináculos de telhado e muros finos |

---

## 2. Estudo aprofundado de Janelas

O uso de janelas é o ponto mais forte do prefab: são **468 células de `Furniture_Tavern_Window`** organizadas em **165 agrupamentos**, mais **22 células de `Deco_Iron_Bars`** em torres e aberturas fortificadas.

### Tipos e IDs
- **Janela principal:** `Furniture_Tavern_Window` (caixilho de madeira escura com vidro quadriculado quente). No HyColonies atual, nosso equivalente disponível é `GLASS` (`Furniture_Village_Window`), que se orienta sozinha pela parede; quando usamos `GLASS:FACE`, usa-se `:N`/`:S` em paredes ao longo de X e `:E`/`:W` em paredes ao longo de Z.
- **Grade / respiradouro fortificado:** `Deco_Iron_Bars` (usado no topo da torre em Y=32..40 e porões em Y=3).

### Tamanhos e agrupamentos encontrados
| Formato (L×A) | Células | Ocorrências | Onde aparece |
|---|---:|---:|---|
| `1×2` vertical | 2 | **92** | Janela padrão do 2º andar (enxaimel) e janelas secundárias do térreo |
| `1×1` quadrada | 1 | **30** | Respiros de sótão, torre, escadas e pequenas aberturas |
| `3×3` em arco (1+3+3) | 7 | **14** | Frontões/mansardas triangulares sob telhado íngreme |
| `2×2` quadrada larga | 4 | **13** | Térreo de pedra (geralmente com floreira embaixo) |
| `1×3` fenda alta | 3 | **6** | Lateral de torre e paredes altas de pedra |
| `3×4` arco ogival (1+3+3+3) | 10 | **5** | Fachadas monumentais de pedra no térreo/mezanino |
| `3×2` horizontal | 6 | **4** | Galerias e salões |
| `5×3` monumental (3+5+5) | 13 | **1** | Grande janela central da fachada principal |

### Recuo em relação à parede
- **110 de 165 agrupamentos (67%) são recuados 1 bloco** em relação a uma moldura, galeria ou beiral avançado.
- Nas paredes de pedra monumentais, a janela fica no plano da parede (Z0) e a moldura (arco de `Rock_Stone_Brick_Stairs` + `Half` no topo, pilares finos de `Wood_Softwood_Beam` nas laterais e peitoril de escadas invertidas) projeta-se **1 bloco para fora** (Z0-1).
- No 2º andar de enxaimel, a janela fica recuada atrás de uma **galeria/sacada de 1 bloco** com guarda-corpo (`Wood_Goldenwood_Fence`) e colunas finas (`Wood_Goldenwood_Beam`).
- **Iluminação interna:** 74 `Deco_Lantern` ficam 1 bloco **atrás** das janelas no interior, fazendo o vidro brilhar em tom quente sem poluir a fachada externa.

### Molduras, peitoris, persianas e floreiras
- **Verga (topo):** `Rock_Stone_Brick_Stairs` (53×) invertida ou formando arco, `Wood_Village_Wall_Full` (59×) ou viga horizontal `Wood_Beech_Trunk`.
- **Peitoril (base):** `Rock_Stone_Brick_Stairs` (42×) invertida, `Wood_Softwood_Planks_Half` (6×) ou `Rock_Stone_Brick_Half`.
- **Ombreiras / “persianas”:** nas paredes de enxaimel, o próprio `Wood_Village_Wall_Full` + pilastra `Wood_Beech_Trunk` cria moldura natural; nas janelas de pedra, `Rock_Stone_Brick_Pillar_Middle` e `Wood_Softwood_Beam` atuam como ombreiras finas verticais.
- **Floreiras:** sob janelas `2×2` do térreo, 1 bloco à frente: `Furniture_Tavern_Planter` (ou `PLANTER` no nosso mod) ladeado por `Rock_Stone_Brick_Half`, com flores (`Plant_Flower_Common_Red/Blue/Violet`) sobre os vasos.

### Ritmo na fachada e diferenças por andar
- **Térreo (Y=2..10, pedra):** janelas maiores e mais sólidas (`2×2`, `3×4` em arco ou `1×2` com verga de escada), espaçadas por 2 a 3 blocos de pedra mesclada. Floreiras e trepadeiras na base.
- **2º Andar (Y=13..15, enxaimel):** **ritmo rigoroso de 4 blocos**: `Tronco (L) — Reboco (P) — Janela 1×2 (W) — Reboco (P) — Tronco (L)`. Nunca duas janelas coladas sem montante.
- **Frontão / Mansarda (Y=17..25):** janelas `3×3` em arco (1+3+3) centralizadas no triângulo do telhado, emolduradas por `Wood_Beech_Trunk` e protegidas por beiral de 1 bloco.
- **Torre (Y=28..40):** aberturas estreitas `1×1` e `Deco_Iron_Bars` para dar leitura defensiva.

```
Elevação — Ritmo de 2º andar (módulo 4)    Corte — Janela 3x4 em arco (recuo 1 bl.)
  [Beiral Redwood_Roof_Hollow]               Parede (Z0)     Moldura (Z0-1)
  L  P  P  P  L  P  P  P  L                  B B B B B       . . h . .   (Half)
  L  P  W  P  L  P  W  P  L   (W = 1x2)      B B W B B       s s h s s   (Stairs)
  L  P  W  P  L  P  W  P  L                  B W W W B       s . . . s
  L  P  P  P  L  P  P  P  L                  B W W W B       b . . . b   (Beam)
  [Sacada: G  F  F  F  G ]                   B W W W B       k . . . k   (Cobble/Pillar)
  [Mísula: ^  _  _  _  ^ ]                   B B B B B       s k k k s   (Peitoril)
```

---

## 3. As 10 técnicas de movimento de parede

### Técnica 1 — Base de pedra mesclada (Brick + Cobble)
Mistura orgânica (~55% `Rock_Stone_Brick` + ~45% `Rock_Stone_Cobble`) no térreo e rodapé, quebrando qualquer aspecto de parede lisa. No HyColonies, reforçamos a base com `STONE_BRICK_MOSSY` e `STONE_COBBLE_MOSSY`.
```
B C B B C B
C B B C B B
B B C B C B  <- Y=1..2: adicionar MOSSY (~30%)
```

### Técnica 2 — Transição de material por andar com cinta de tronco
O térreo é 100% pedra; na linha do piso do 2º andar entra uma cinta horizontal de `Wood_Beech_Trunk` (no nosso mod: `WOOD_LOG:X` / `:Z`), e acima dela nasce o enxaimel de `Wood_Village_Wall_Full` (`PLASTER_TIMBER`).
```
Y+2: L P W P L   (PLASTER_TIMBER + WOOD_LOG)
Y+1: L L L L L   (Cinta horizontal WOOD_LOG:X)
Y+0: B C B C B   (Pedra do térreo)
```

### Técnica 3 — Galeria / sacada avançada 1 bloco sobre mísulas invertidas
O andar superior ganha profundidade real avançando 1 bloco em peças leves: mísulas de `Wood_Softwood_Stairs` invertidas (`STAIRS_WOOD:*_INV`) + lajes `WOOD_HALF:TOP`, guarda-corpo `FENCE` e colunas finas `WOOD_BEAM`.
```
Corte lateral (fora <- -> dentro):
  [Telhado]  a  A
  Coluna     G  P  (G = WOOD_BEAM)
  Guarda-c.  F  P  (F = FENCE)
  Mísula     ^  L  (^ = STAIRS_WOOD:S_INV)
  Parede     .  B  (Térreo recuado)
```

### Técnica 4 — Vigas finas (`Beam`) e mãos-francesas (`Branch_Short`) sub-bloco
`Wood_Goldenwood_Beam`, `Wood_Hardwood_Beam` e `Wood_Beech_Branch_Short` (no nosso mod: `WOOD_BEAM` e `WOOD_BRANCH:N/E/S/W`) quebram a grade de 1×1×1 sob beirais, cantos e galerias, criando silhueta leve sem fechar a visão.
```
  A A A A A   (Beiral)
  / . . . /   (WOOD_BRANCH apoiando beiral)
  B P W P B   (Parede)
```

### Técnica 5 — Pilares e muros finos de pedra nos cantos e encontros
`Rock_Stone_Brick_Pillar_Base`/`_Middle` e `Rock_Stone_Brick_Wall` (no nosso mod: `STONE_WALL_THIN`) criam quinas chanfradas e contrafortes finos nos cantos das paredes de pedra.
```
  w B B B w   (w = STONE_WALL_THIN na quina/contraforte)
  w B W B w
  C C C C C
```

### Técnica 6 — Janelas recuadas com verga e peitoril de escada/meio-bloco
Como detalhado na seção 2: `STAIRS_STONE:*_INV` ou `WOOD_HALF:TOP` na verga/peitoril e `WOOD_BEAM` nas ombreiras dão sombra real à janela.

### Técnica 7 — Beirais profundos vazados (`Roof_Hollow`) + telhado íngreme (`Roof_Steep`)
O town square combina `Wood_Redwood_Roof_Steep` com `Wood_Redwood_Roof_Hollow` (`ROOF_HOLLOW`) nas bordas e empenas, deixando o caibro/vão aparecer por baixo e evitando massa pesada de telhado.

### Técnica 8 — Mansardas e frontões triangulares com enxaimel
Telhados longos são quebrados por mansardas salientes em enxaimel (`PLASTER_TIMBER` + `WOOD_LOG`) com janela central `1×2` ou `3×3` em arco, criando ritmo vertical na cobertura.

### Técnica 9 — Trepadeiras, musgo e vegetação assimétrica
`Plant_Vine_Wall` (`VINE_WALL:N/E/S/W`) escorrendo assimetricamente em 1 ou 2 pontos da fachada (nunca simétrico dos dois lados!), combinado com `Plant_Bush_Green` (`BUSH`), gramas de alturas diferentes (`GRASS_TALL`, `FERN`) e `MOSS_RUG` na base.

### Técnica 10 — Iluminação em duas camadas (fachada + interior)
`Deco_Lantern` sobre mísulas/postes e atrás das janelas, mais `Deco_Lantern_Ceiling` sob arcos. No HyColonies, usamos `WALL_LANTERN:FACE` na parede da fachada (entre a janela superior e o beiral da entrada) e `LANTERN` nos interiores.

---

## 4. Direção de arte expandida (paleta, telhados, proporções, composição e chão)

1. **Paleta e cores:**
   - **Base neutra fria:** cinza-pedra variado (`Stone_Brick` + `Stone_Cobble`).
   - **Corpo quente claro:** creme com linhas marrons (`Wood_Village_Wall_Full`) + madeira média/escura (`Beech`/`Oak`/`Hardwood`).
   - **Destaque quente:** telhado vermelho-terracota escuro (`Redwood_Roof`) + detalhes dourados (`Goldenwood_Beam`/`_Fence`) + cristas terracota (`Sandstone_Red_Brick_Wall`).
   - **Acento de marcação:** azul-petróleo (`Runic_Teal_Brick`) reservado apenas à torre principal, mais cores vivas nas barracas/banners para dar vida.
2. **Silhueta e forma dos telhados:**
   - Inclinação **íngreme** (`Steep` 45°–60°), empenas pronunciadas, mansardas quebrando planos longos, beiral vazado (`Roof_Hollow`) e pequenos pináculos nas cumeeiras.
3. **Proporções:**
   - Térreo pesado e firme (~4–5 blocos de altura), 2º andar ligeiramente mais leve e articulado em enxaimel (~4 blocos), telhado alto (~40–45% da altura total do prédio).
4. **Composição do conjunto:**
   - Volumes em L ou U abraçando um pátio/praça, com hierarquia clara de alturas (casas/galpões mais baixos → Prefeitura/marco mais alto).
5. **Chão e calçamento ao redor:**
   - Nunca piso de um bloco só: mistura orgânica de `Soil_Grass`, `Soil_Gravel`, `Soil_Gravel_Mossy`, `Rock_Stone_Cobble` e meios-blocos (`Cobble_Half`/`Brick_Half`) nas bordas dos caminhos, com tufos de grama e arbustos nas quinas dos prédios.

---

## 5. Blocos vanilla úteis para pedir ao Codeiro (futuro)

Estes blocos existem no vanilla 0.8.3 e aparecem no town square, mas **ainda não existem** no `BlueprintMaterial` do HyColonies (não foram usados nesta aplicação):

| ID vanilla 0.8.3 | Motivo / onde agrega |
|---|---|
| `Furniture_Tavern_Window` | Janela com caixilho mais rico e quente para Prefeituras/Casas Nv3–4 |
| `Wood_Redwood_Roof_Steep`, `_Hollow`, `_Roof` | Telhado vermelho-madeira (paleta assinatura do town square) |
| `Wood_Goldenwood_Beam` e `Wood_Goldenwood_Fence` | Colunas finas e guarda-corpos dourados nas galerias Nv3–4 |
| `Rock_Stone_Brick_Pillar_Middle` e `_Base` | Pilares de pedra para cantos, pórticos leves e molduras de arco |
| `Rock_Stone_Brick_Wall` | Muro fino de tijolo de pedra (hoje só temos cobble em `STONE_WALL_THIN`) |
| `Rock_Sandstone_Red_Brick_Wall` | Pináculos de cumeeira e balaustradas quentes |
| `Rock_Runic_Teal_Brick` (+ `_Half`, `_Stairs`) | Acento azul-petróleo para torres e marcos de Prefeitura Nv4 |
| `Deco_Lantern_Ceiling` | Lanterna suspensa sob beirais e arcos |
| `Deco_Iron_Bars` | Grades para torres, Prefeitura Fortificada e Armazém Cofre |
| `Plant_Flower_Common_Red` / `Blue` / `Yellow` | Flores coloridas sobre floreiras (`PLANTER`) e jardins assimétricos |
| `Soil_Gravel` / `Soil_Gravel_Mossy` | Calçamento orgânico nos pátios e entradas |
