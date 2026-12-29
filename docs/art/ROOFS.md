# Telhados no Hytale 0.8.3 — Guia Técnico e Diretrizes para Blueprints

> **Fonte:** análise direta dos arquivos do jogo em `/workspace/hytale-assets/vanilla/` (`Server/Item/Items/Wood/Softwood/Wood_Softwood_Roof*.json`, `Server/Item/Items/Rock/Slate/Rock_Slate_Brick_Roof*.json`, `Server/Item/Block/Hitboxes/Structure/Stairs/*.json`, `Server/Item/CustomConnectedBlockTemplates/RoofConnectedBlockTemplate.json` e modelos `.blockymodel` em `Common/Blocks/Structures/Roofs/`).

---

## 1. Geometria Real das 4 Variantes no Vanilla

Todas as medidas abaixo foram **confirmadas** diretamente nos `.blockymodel` (escala: `32 px = 1 bloco`) e nos arquivos de hitbox do jogo.

![Geometria das peças de telhado no Hytale 0.8.3](roofs_geometry.png)

| Variante | IDs Vanilla (Softwood / Slate) | Ocupação (X × Y × Z) | Ângulo | Hitbox Vanilla | Observação crítica para Blueprints |
|---|---|---|---|---|---|
| **Normal** | `Wood_Softwood_Roof`<br>`Rock_Slate_Brick_Roof` | **1 × 1 × 1** bloco | **45°** (1:1) | `Stairs` / `Stairs_Thin` | Sobe 1 bloco em Y a cada 1 bloco horizontal. |
| **Steep** (íngreme) | `Wood_Softwood_Roof_Steep`<br>`Rock_Slate_Brick_Roof_Steep` | **1 × 2 × 1** blocos | **63,4°** (2:1) | `Stairs_Steep` | **Ocupa 2 blocos de altura** (`Y=[0, 2]`). A célula `(x, y+1, z)` logo acima fica ocupada pela metade superior da rampa e **deve ficar `AIR`**. O próximo degrau sobe `y+2`. |
| **Shallow** (raso) | `Wood_Softwood_Roof_Shallow`<br>`Rock_Slate_Brick_Roof_Shallow` | **1 × 1 × 2** blocos | **26,6°** (1:2) | `Stairs_Shallow` | **Estende 1 bloco para trás** (`Z=[-1, 1]`, lado alto `-Z`), com `"Width": 2` no `ConnectedBlockRuleSet`. A célula 1 bloco atrás (`back(FACE)`) **deve ficar `AIR`** para evitar sobreposição. |
| **Flat** (plano/cumeeira) | `Wood_Softwood_Roof_Flat`<br>`Rock_Slate_Brick_Roof_Flat` | **1 × 0,2~0,5 × 1** bloco | **0°** | `Block_Flat` | Laje baixa sem conexão automática. Ideal para cumeeiras de largura ímpar/larga, beirais planos e transições. |

### Detalhes dos modelos `.blockymodel`
- **Madeira (`Wood_Softwood_Roof*`)** usa a família `Slope_Hay*.blockymodel` com textura `Softwood.png`:
  - `Slope_Hay.blockymodel`: X `[-16, 16]` (1,0b), Y `[0, 41]` (~1,29b com telha sobressaindo), Z `[-19.5, 21.8]` (~1,29b).
  - `Slope_Hay_Steep.blockymodel`: Y `[9, 76.9]` (~2,1b), Z `[-17, 21.4]` (~1,2b).
  - `Slope_Hay_Shallow.blockymodel`: Y `[0, 37.4]` (~1,17b), Z `[-48, 16.3]` (**2,01b**, estendendo 32 px para `-Z`).
  - `Flat_Hay.blockymodel`: 1 × 0,54 × 1 bloco.
- **Ardósia (`Rock_Slate_Brick_Roof*`)** usa a família `Metal_Roof*.blockymodel`:
  - `Metal_Roof.blockymodel`: `Slope_Top` rotacionado a exatos **45°**.
  - `Metal_Roof_Steep.blockymodel`: `Slope_Base` 32×64×32, `Slope_Top` a **63,4°**.
  - `Metal_Roof_Shallow.blockymodel`: `Slope_Base` 32×32×64 (`Z=[-48, 16]`), `Slope_Top` a **26,6°**.
  - `Metal_Roof_Flat.blockymodel`: 1 × 0,19 × 1 bloco (laje bem fina).

---

## 2. Orientação Padrão e Mapa `FACE -> Rotação`

![Orientação FACE e sistema de cantos](roofs_orientation.png)

### Orientação padrão (`Yaw = 0`) — **Confirmado**
Tanto nos modelos `.blockymodel` quanto nas hitboxes (`Stairs.json`, `Stairs_Steep.json`, `Stairs_Shallow.json`), no campo `"Supporting": {"Down":[{}], "North":[{}]}` e nas regras do `RoofConnectedBlockTemplate.json`:
- O **lado ALTO** (parede traseira da cunha) fica em **`-Z` (Norte / `North`)**.
- O **lado BAIXO** (para onde a rampa **DESCE** e a água escorre) aponta para **`+Z` (Sul / `South`)**.

### Convenção no Blueprint HyColonies (`MATERIAL:FACE`)
Na `palette` do blueprint, `FACE` indica **para onde a rampa DESCE**:

| `FACE` no Blueprint | Direção no Mundo (Eixo) | Lado Alto (Supporting) | Rotação `Yaw` Nativa (Hytale) | Status |
|---|---|---|---|---|
| `S` | `+Z` (Sul) | `-Z` (Norte) | `Yaw = 0` | **Confirmado** |
| `N` | `-Z` (Norte) | `+Z` (Sul) | `Yaw = 180` | **Confirmado** |
| `E` | `+X` (Leste) | `-X` (Oeste) | `Yaw = 90` ou `270` | **Inferido** (confirmar sinal de rotação no `RotationTuple` do SDK Java) |
| `W` | `-X` (Oeste) | `+X` (Leste) | `Yaw = 270` ou `90` | **Inferido** (oposto de `E`) |

> **Nota sobre `VariantRotation`:** `Wood_Softwood_Roof*` usa `VariantRotation: "NESW"`; `Rock_Slate_Brick_Roof*` usa `VariantRotation: "UpDownNESW"`. Ambos aceitam as 4 rotações cardinais no eixo Y.
> **Nota sobre `transformedBlocks(level, rotationSteps, mirrored)`:** quando o jogador gira ou espelha um prédio inteiro ao posicionar no mundo, o código Java precisa também girar/espelhar o `FACE` de cada bloco de telhado!

---

## 3. Cantos (Internos e Externos) e Cumeeira

### Cantos — **Confirmado**
- **Não existe item separado para canto de telhado no vanilla.**
- Cada bloco inclinado (`_Roof`, `_Roof_Steep`, `_Roof_Shallow`) define 4 estados internos em `BlockType.State.Definitions`:
  - `Corner_Left`, `Corner_Right` (cantos externos, usados em telhados 4 águas / pirâmides)
  - `Inverted_Corner_Left`, `Inverted_Corner_Right` (cantos internos / águas-furtadas, usados em casas em L ou encontros de alas)
- O `ConnectedBlockRuleSet` (`"Type": "Roof"`) usa `RoofConnectedBlockTemplate.json` para trocar automaticamente o bloco para o estado de canto certo conforme os vizinhos.
- **Ponto de atenção para o código Java:** verificar se `BlockOperations.setBlock` dispara a resolução de `ConnectedBlockRuleSet` no servidor do Hytale. Se não disparar automaticamente no placement programático, o colocador de blueprints precisará chamar o update de connected-blocks nos vizinhos ou aplicar explicitamente os states `Corner_Left` / `Corner_Right` / `Inverted_Corner_*` / `Topper`.

### Cumeeira e Topper — **Confirmado**
1. **Telhado 2 águas de largura par** (ex.: 6 blocos): duas faixas opostas (`N` e `S`, ou `E` e `W`) se encontram no centro formando um pico triangular limpo.
2. **Telhado 2 águas de largura ímpar** (ex.: 7 blocos) ou **topo largo** (como com `_STEEP` ou `_SHALLOW`): usar `ROOF_FLAT` / `ROOF_SLATE_FLAT` na linha central da cumeeira.
3. **Telhado 4 águas / pirâmide** (ex.: torre ou pavilhão): o vanilla possui o estado `Topper` (`Topper.blockymodel` / `Metal_Roof_Ridge_Topper.blockymodel`) quando cercado nos 4 lados inferiores por `RoofFace`. Como fallback universal (e independente de connected blocks), `ROOF_FLAT` / `ROOF_SLATE_FLAT` fecha o topo sem buracos.
4. **Empenas (gables):** em telhados 2 águas, as pontas laterais devem ser fechadas com parede (`WOOD_PLANK` ou `STONE_WALL`) sob as rampas para evitar aberturas triangulares vazias.

---

## 4. Diretrizes de Inclinação por Estilo no HyColonies

| Estilo / Prédio | Inclinação | Material Base |
|---|---|---|
| **Prefeitura** (Clássica, Com Pátio, Fortificada) e **Casa — Sobrado de Pedra** | **Steep** (63,4°) | `ROOF_STEEP` / `ROOF_SLATE_STEEP` + `_FLAT` |
| **Casas** (Chalé Clássico, Casa em L), **Oficina do Construtor**, **Horta em Cruz**, **Posto do Entregador** | **Normal** (45°) | `ROOF` / `ROOF_SLATE` + `_FLAT` |
| **Armazéns** (Madeira e Pedra), **Depósito de Obras**, **Celeiro da Fazenda**, **Acampamento de Lenhador** (Serraria e Pátio), **Estação de Entregas** | **Shallow** (26,6°) | `ROOF_SHALLOW` / `ROOF_SLATE_SHALLOW` + `_FLAT` |
