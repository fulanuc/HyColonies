# Emblemas, Estandartes e Mapa da Colônia — HyColonies

Autor: Arteiro · Data: 29/12/2026 (horário de Brasília)
Folha de contato resumida: [`resumo.png`](resumo.png)

## 1. Visão Geral das Entregas

Todos os arquivos estão em `/workspace/hycolonies/docs/art/flags/`, gerados em pixel art nítido (nearest-neighbor, escala inteira, alpha estritamente `0` ou `255`, zero pixel semitransparente nas bordas):

| Entrega | Arquivo / Pasta | Descrição |
|---|---|---|
| Máscaras 32×32 | `masks_32/emblem_<id>_32.png` | 12 padrões em máscara de 2 cores + contorno fixo |
| Máscaras 64×64 | `masks_64/emblem_<id>_64.png` | Mesmos 12 padrões em escala inteira ×2 (64×64) |
| Exemplos + Paleta | `emblemas_exemplos.png` | 12 padrões × 3 combinações de cor + paleta de 16 cores |
| Mockup Estandarte | `mockup_estandarte.png` | Estandarte vertical, prévia `blockymodel` 1×2 blocos, UV 64×128 e aplicação na Prefeitura e Posto de Guarda |
| Marcadores de Mapa | `markers_16/`, `markers_24/`, `markers_32/` + `marcadores_mapa.png` | 8 ícones de prédio + 1 marcador da colônia em 16, 24 (pino) e 32 px |
| Planta da Cidade | `mockup_planta_cidade.png` | Tela de planta aérea no padrão `.ui` do HyColonies com legenda e filtros |
| Nome Colorido | `mockup_nome_colono.png` | Nameplate sobre a cabeça no mundo + lista de colonos (`HyColoniesColonistList.ui`) |
| Folha de Contato | `resumo.png` | Resumo visual único de todas as entregas para revisão rápida |

---

## 2. Paleta Oficial da Colônia (16 cores)

Alinhada 1:1 com `ColonyColor.java` e com os 16 blocos de lã vanilla `Cloth_Block_Wool_*` do Hytale 0.8.3:

| ID (`ColonyColor`) | Nome (PT) | Hex | Bloco Vanilla Placeholder |
|---|---|---|---|
| `white` | Branco | `#F2F2F2` | `Cloth_Block_Wool_White` |
| `light_gray` | Cinza Claro | `#B8BCC2` | `Cloth_Block_Wool_Gray_Light` |
| `gray` | Cinza | `#6E7378` | `Cloth_Block_Wool_Gray` |
| `black` | Preto | `#23252A` | `Cloth_Block_Wool_Black` |
| `red` | Vermelho | `#C8322E` | `Cloth_Block_Wool_Red` |
| `light_red` | Vermelho Claro | `#F08A80` | `Cloth_Block_Wool_Red_Light` |
| `orange` | Laranja | `#E8862A` | `Cloth_Block_Wool_Orange` |
| `yellow` | Amarelo | `#F2CF3E` | `Cloth_Block_Wool_Yellow` |
| `light_green` | Verde Claro | `#8ED35A` | `Cloth_Block_Wool_Green_Light` |
| `green` | Verde | `#3E8E41` | `Cloth_Block_Wool_Green` |
| `cyan` | Ciano | `#2FB5B5` | `Cloth_Block_Wool_Cyan` |
| `light_blue` | Azul Claro | `#7FC4F0` | `Cloth_Block_Wool_Blue_Light` |
| `blue` | Azul | `#2F55B8` | `Cloth_Block_Wool_Blue` |
| `purple` | Roxo | `#7B3FB5` | `Cloth_Block_Wool_Purple` |
| `pink` | Rosa | `#EE8FC0` | `Cloth_Block_Wool_Pink` |
| `light_orange` | Laranja Claro | `#F5B874` | `Cloth_Block_Wool_Orange_Light` |

---

## 3. Os 12 Padrões de Emblema

Todos usam os IDs já definidos em `EmblemPattern.java`:

1. `stripes_h` — Listras Horizontais (Faixa)
2. `stripes_v` — Listras Verticais (Pala)
3. `cross` — Cruz
4. `saltire` — Aspa (Cruz diagonal em X)
5. `chevron` — Chevron (V apontando para cima)
6. `border` — Bordadura (Moldura interna)
7. `diamond` — Losango
8. `sun` — Sol (8 raios)
9. `tree` — Árvore Kweebec
10. `star` — Estrela (5 pontas)
11. `tower` — Torre de Castelo
12. `wheat` — Espiga de Trigo

> Nota: Os 4 padrões extras do enum (`plain`, `circle`, `triangle`, `crescent`) seguem exatamente o mesmo esquema de máscara e podem ser adicionados na mesma pasta sem alterar código.

---

## 4. Esquema de Máscara e Tingimento (2 cores)

Cada máscara PNG RGBA (`32×32` e `64×64`) usa **cores-chave exatas** e **alpha binário (0 ou 255)** para permitir tingimento determinístico sem artefatos:

| Cor-chave na Máscara | RGBA | Significado | Regra de Tingimento no Código |
|---|---|---|---|
| `#FF0000` | `(255, 0, 0, 255)` | Cor Primária (fundo do escudo) | Substituir por `primary` (`ColonyColor.getRgb()`) |
| `#00FF00` | `(0, 255, 0, 255)` | Cor Secundária (desenho heráldico) | Substituir por `secondary` (`ColonyColor.getRgb()`) |
| `#0000FF` | `(0, 0, 255, 255)` | Sombra da Primária (borda interna) | Substituir por `darken(primary, 0.74)` (ou `primary` no modo flat) |
| `#00FFFF` | `(0, 255, 255, 255)` | Sombra da Secundária | Substituir por `darken(secondary, 0.74)` (ou `secondary` no modo flat) |
| `#2A1A10` | `(42, 26, 16, 255)` | Contorno fixo (Tinta) | **Não tingir** — manter fixo |
| `#00000000` | `(0, 0, 0, 0)` | Fundo transparente | **Não tingir** — manter transparente |

---

## 5. Recomendação para o Estandarte no Jogo (`blockymodel`)

Analisando os banners nativos do Hytale 0.8.3 (`Furniture_Human_Ruins_Banner.json` e `Furniture_Outlander_Banner.json`):
- O jogo usa `DrawType: "Model"`, `CustomModel` (`.blockymodel`), `CustomModelAnimation` (`Banner_Swing.blockyanim`) e `CustomModelTexture` em **64×128 RGBA**.
- **Recomendação:** usar um **`blockymodel` próprio** (`ColonyBanner.blockymodel`, 1×2 blocos, mastro vertical + trava superior + 2 quads de pano com cauda chanfrada) reaproveitando a animação de balanço `Banner_Swing.blockyanim` e rotação `VariantRotation: "NESW"`.
- **Como tingir a textura 64×128:** manter o mastro, ponteira dourada e ferragens fixos no UV (`x=44..63`, `y=98..127`), e aplicar o mesmo esquema de máscara (`#FF0000` / `#00FF00`) na região do pano (`x=0..41`, `y=0..96`). Enquanto não houver tint RGB dinâmico por instância de bloco no motor, o código pode gerar/registrar a textura composta por colônia ou usar variantes pré-geradas por `(pattern, primary)` com fallback nos blocos `Cloth_Block_Wool_*`.

---

## 6. Caminhos Previstos no Pacote de Assets (`src/main/resources/`)

Alinhado aos métodos `bannerTextureId()`, `mapIconId()` e `uiIconId()` de `EmblemPattern.java`:

- **Modelo e animação do estandarte:**
  - `Common/Blocks/HyColonies/Flags/ColonyBanner.blockymodel`
  - `Common/Blocks/HyColonies/Flags/Banner_<pattern>.png` (64×128 RGBA, textura final ou máscara)
  - `Server/Item/Items/HyColonies/HyColonies_Colony_Banner.json`
- **Ícones de emblema na UI (32×32 ou 64×64):**
  - `Common/UI/Custom/Pages/Flags/Emblem_<pattern>.png`
  - `Common/UI/Custom/Pages/Flags/Masks/Emblem_<pattern>_32.png`
  - `Common/UI/Custom/Pages/Flags/Masks/Emblem_<pattern>_64.png`
- **Marcadores do Mapa do Mundo (16×16, 24×24 pino e 32×32):**
  - `Common/UI/WorldMap/MapMarkers/HyColonies_Colony_<pattern>.png` (marcador da colônia com emblema)
  - `Common/UI/WorldMap/MapMarkers/HyColonies_Map_town_hall.png`
  - `Common/UI/WorldMap/MapMarkers/HyColonies_Map_house.png`
  - `Common/UI/WorldMap/MapMarkers/HyColonies_Map_builder_hut.png`
  - `Common/UI/WorldMap/MapMarkers/HyColonies_Map_farm.png`
  - `Common/UI/WorldMap/MapMarkers/HyColonies_Map_lumberjack.png`
  - `Common/UI/WorldMap/MapMarkers/HyColonies_Map_warehouse.png`
  - `Common/UI/WorldMap/MapMarkers/HyColonies_Map_courier_hut.png`
  - `Common/UI/WorldMap/MapMarkers/HyColonies_Map_guard_post.png`
- **Tela de Planta da Cidade:**
  - `Common/UI/Custom/Pages/HyColoniesCityPlan.ui`

---

## 7. O que o Código (Java) Precisa

1. **Compositor de máscara (tint):** função utilitária que recebe `(BufferedImage mask, ColonyColor primary, ColonyColor secondary)` e substitui `#FF0000`, `#00FF00`, `#0000FF` e `#00FFFF` conforme a tabela da seção 4.
2. **Material de blueprint `BANNER`:** adicionar suporte a `BANNER:N/E/S/W` nos blueprints da Prefeitura (2 na entrada + 1 na torre) e do Posto de Guarda (flancos + fachada), resolvendo para o bloco `HyColonies_Colony_Banner` com a cor/emblema da colônia.
3. **Registro de marcadores no WorldMap:** vincular cada `BuildingType` ao respectivo `HyColonies_Map_<tipo>.png` (24×24 pino para mapa aberto / 16×16 para minimapa) e o centro da colônia a `HyColonies_Colony_<pattern>.png`.
4. **Legibilidade de cores no Nameplate e na Lista de Colonos (`HyColoniesColonistRow.ui`):**
   - Fundo do nameplate sempre escuro (`#0E131B` a 85% de opacidade) com borda/barra lateral na cor exata `ColonyColor.hex()`.
   - Para cores com luminância baixa (`0.299*R + 0.587*G + 0.114*B < 60`, ex.: `black #23252A`), aplicar clareamento no texto do nome (ou `#A0A8B4`) mantendo o hex original na barra lateral e no emblema.
5. **Tela `HyColoniesCityPlan.ui`:** renderizar a vista aérea dos prédios registrados na colônia (coordenadas X/Z e pegada), sobrepondo os pinos 24×24, o retângulo de fronteira na cor da colônia e o painel lateral de legenda.
