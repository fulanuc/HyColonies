# Sistema de UI — HyColonies (Especificação Técnica e Assets Finais)

Autor: Arteiro · Atualizado em: 29/12/2026 (horário de Brasília, UTC-3)
Direção aprovada pelo Rômulo: **Direção B — Hytale Nativo Dourado**, compatível com `Common.ui` do Hytale 0.8.3.

---

## 1. Resumo da entrega (Assets + Tema + Restyle)

- **Pasta de assets no mod:** `src/main/resources/Common/UI/Custom/HyColonies/` (103 PNGs finais + `HyColoniesTheme.ui`).
  - Pixel art nítido: **0 pixels semitransparentes** (`alpha` estritamente `0` ou `255`), ícones em escala inteira (`NEAREST`), e miolo 9-slice 100% uniforme em todos os `Border` declarados.
  - **Importante sobre `TexturePath`:** no Hytale 0.8.3, `TexturePath` é resolvido relativo ao diretório do arquivo `.ui` onde está declarado. Dentro de `HyColonies/HyColoniesTheme.ui`, usa-se `"PanelBg.png"`; dentro de `Pages/*.ui`, importa-se `$T = "../HyColonies/HyColoniesTheme.ui";` e usa-se `"../HyColonies/..."` para caminhos diretos.
- **Telas existentes restilizadas (13 arquivos em `Common/UI/Custom/Pages/`):**
  1. `HyColoniesOverview.ui`
  2. `HyColoniesBuildingList.ui`
  3. `HyColoniesBuildingRow.ui`
  4. `HyColoniesBuildingInspector.ui`
  5. `HyColoniesColonistList.ui`
  6. `HyColoniesColonistRow.ui`
  7. `HyColoniesColonistInspector.ui`
  8. `HyColoniesEventLog.ui`
  9. `HyColoniesEventLogRow.ui`
  10. `HyColoniesPlacement.ui`
  11. `HyColoniesCityPlan.ui`
  12. `HyColoniesCityPlanLegendRow.ui`
  13. `HyColoniesCityPlanListRow.ui`
- **Preservação de compatibilidade:** todos os `#IDs` usados pelo Java foram mantidos intactos (validação automatizada: `idErrors=0, syntaxErrors=0, refErrors=0`). Nenhum arquivo `.java` foi alterado.
- **Backup dos `.ui` originais:** `/workspace/hycolonies-renders/ui_backup_2026-12-29/`.
- **Prévias visuais (montadas com os PNGs reais):**
  - `docs/art/ui/previews/contact_sheet_assets.png`
  - `docs/art/ui/previews/preview_01_prefeitura.png`
  - `docs/art/ui/previews/preview_02_log_eventos.png`
  - `docs/art/ui/previews/preview_03_lista_predios.png`

---

## 2. Paleta e tokens (`HyColoniesTheme.ui`)

| Token | Cor Hex | Uso |
|---|---|---|
| `@HyBg` / `@HyBgDeep` | `#171d26` / `#11161e` | Fundo do painel / fundo de inputs e trilhas |
| `@HyHeaderBg` / `@HyCardBgColor` | `#1e2634` / `#212a38` | Cabeçalho / cards e linhas |
| `@HyGold` / `@HyGoldBright` / `@HyGoldMuted` | `#f5d07a` / `#ffe39c` / `#b88b3b` | Títulos, filetes, cantoneiras e aba ativa |
| `@HyText` / `@HyTextSec` / `@HyMuted` | `#f2f5f9` / `#c4d1e0` / `#8e9fb3` | Texto principal / secundário / metadados |
| `@HyOk` / `@HyWarn` / `@HyErr` / `@HyInfo` | `#8fcb6b` / `#f3c969` / `#e06a5a` / `#8fd3fe` | Status semânticos |

Templates exportados por `HyColoniesTheme.ui`:
`@Panel` (`@HyWindow`), `@Header`, `@Card` (`@HyCard`), `@CardHover`, `@Separator`, `@Tooltip`, `@ButtonPrimary`, `@ButtonGold`, `@ButtonSecondary`, `@ButtonDanger`, `@Tab`, `@TabActive`, `@Chip`, `@ChipActive`, `@CloseButton`, `@TextField`, `@HyScrollbarStyle`.

---

## 3. Lista final de arquivos e `Border` 9-slice

Raiz: `src/main/resources/Common/UI/Custom/HyColonies/`

### 3.1 Texturas 9-slice, ornamentos e controles (44 PNGs)

| Arquivo | Tamanho (px) | 9-slice `Border` | Uso |
|---|---|---|---|
| `PanelBg.png` | `64×64` | `Border: 24` | Moldura principal do popup com cantoneiras douradas |
| `HeaderBg.png` | `128×56` | `HorizontalBorder: 32, VerticalBorder: 0` | Faixa de cabeçalho com filete dourado inferior |
| `DecorTop.png` / `DecorBottom.png` | `160×12` / `160×10` | Fixo | Ornamentos dourados centrais superior e inferior |
| `CardBg.png` / `CardHoverBg.png` | `32×32` | `Border: 8` | Card padrão / card destacado ou selecionado |
| `BtnPrimary_{Default,Hover,Pressed,Disabled}.png` | `32×32` | `Border: 8` | Botão primário verde-esmeralda (4 estados) |
| `BtnGold_{Default,Hover,Pressed,Disabled}.png` | `32×32` | `Border: 8` | Botão nobre ouro (4 estados) |
| `BtnSecondary_{Default,Hover,Pressed,Disabled}.png` | `32×32` | `Border: 8` | Botão secundário ardósia (4 estados) |
| `BtnDanger_{Default,Hover,Pressed,Disabled}.png` | `32×32` | `Border: 8` | Botão destrutivo telha rubra (4 estados) |
| `BtnClose_{Default,Hover,Pressed}.png` | `32×32` | Fixo | Botão fechar `X` (3 estados) |
| `Tab_{Inactive,Hover,Active}.png` | `32×32` | `Border: 6` | Abas de navegação (filete dourado inferior na ativa) |
| `Chip_{Inactive,Hover,Active}.png` | `24×24` | `Border: 6` | Chips de filtro |
| `InputBg.png` / `InputFocusBg.png` | `32×32` | `Border: 6` | Campo de texto normal e em foco |
| `BarTrack.png` | `16×16` | `Border: 4` | Trilha de barra de progresso |
| `BarFill.png`, `BarFillGold.png`, `BarFillInfo.png`, `BarFillDanger.png`, `BarEffect.png` | `16×16` | `Border: 4` | Preenchimentos semânticos e overlay de barra |
| `TooltipBg.png` | `24×24` | `Border: 6` | Fundo de tooltip |
| `Separator.png` | `32×4` | `HorizontalBorder: 8, VerticalBorder: 0` | Separador horizontal com pontas douradas |
| `ScrollTrack.png`, `ScrollThumb.png`, `ScrollThumb_Hover.png` | `12×24` | `Border: 4` | Scrollbar temática (`@HyScrollbarStyle`) |

### 3.2 Ícones pixel art — `Icons/` (32×32, 19 PNGs) e `Icons64/` (64×64, 19 PNGs)

- **Prédios (8):** `Building_TownHall.png`, `Building_House.png`, `Building_BuilderHut.png`, `Building_Farm.png`, `Building_Lumberjack.png`, `Building_Warehouse.png`, `Building_CourierHut.png`, `Building_GuardPost.png`
- **Eventos do Log (5):** `Event_Build.png`, `Event_Colonist.png`, `Event_Resource.png`, `Event_Alert.png`, `Event_Milestone.png`
- **Gerais (6):** `Icon_Upgrade.png`, `Icon_Close.png`, `Icon_Filter.png`, `Icon_Colonist.png`, `Icon_Health.png`, `Icon_Mood.png`

### 3.3 Marcadores e máscaras de bandeira integrados (21 PNGs)

- **`Markers/` (9 PNGs, 32×32):** `marker_builder_hut_32.png`, `marker_colony_center_32.png`, `marker_courier_hut_32.png`, `marker_farm_32.png`, `marker_guard_post_32.png`, `marker_house_32.png`, `marker_lumberjack_32.png`, `marker_town_hall_32.png`, `marker_warehouse_32.png`
- **`Flags/` (12 PNGs, 64×64):** `emblem_border_64.png`, `emblem_chevron_64.png`, `emblem_cross_64.png`, `emblem_diamond_64.png`, `emblem_saltire_64.png`, `emblem_star_64.png`, `emblem_stripes_h_64.png`, `emblem_stripes_v_64.png`, `emblem_sun_64.png`, `emblem_tower_64.png`, `emblem_tree_64.png`, `emblem_wheat_64.png`

---

## 4. Checklist de integração para o bot de código (Java)

Nenhuma alteração Java foi feita pelo Arteiro. Abaixo está o que precisa de suporte no código para completar o padrão de telas:

### 4.1 Telas novas a registrar no `PageManager` / comandos / City Cane
1. **`HyColoniesWarehouse.ui` (Armazém — nova):**
   - *Dados necessários:* capacidade usada/total (`usedSlots`, `maxSlots`), lista de itens em estoque (`itemId`, `displayName`, `qty`, `category`), pedidos pendentes (`requestId`, `buildingName`, `itemName`, `missingQty`, `priority`), status dos entregadores (`courierName`, `state`, `queueSize`).
2. **`HyColoniesFlagEditor.ui` (Editor de Bandeira — nova):**
   - *Dados necessários:* padrão atual (`patternId` entre os 12 `Flags/emblem_*_64.png` + 4 extras se o código mantiver `plain/circle/triangle/crescent`), `primaryColorHex`, `secondaryColorHex`, paleta de 16 cores permitidas e callback de salvar na `ColonyRecord`.
3. **`HyColoniesCityPlan.ui` (Planta da Cidade — já registrada em `ColonyMapPage.java`):**
   - *Já restilizada com `HyColoniesTheme.ui`.*
   - *Evolução sugerida no código:* trocar os quadrados coloridos simples por marcadores `Markers/marker_*_32.png` sobre o `#PlanCanvas` e adicionar botão de teleporte/foco direto no prédio selecionado.
4. **`HyColoniesCaneMenu.ui` (Menu rápido da City Cane — nova):**
   - *Dados necessários:* tier da City Cane equipada (`T1..T4`), colônia ativa (nome/nível ou "nenhuma"), permissões de cada atalho e ações para abrir Prefeitura, Lista de Prédios, Modo Visão Aérea, Planta da Cidade, Editor de Bandeira e Log de Eventos.

### 4.2 Evoluções em telas existentes (que exigem novos IDs/dados no Java)
- **Log de Eventos (`HyColoniesEventLog.ui` + `EventLogPage.java`):**
  - Substituir (ou complementar) o botão único `#BtnCategory` pelos 5 chips clicáveis com `$T.@Chip` / `$T.@ChipActive`:
    - `#FilterAll` (Todos)
    - `#FilterBuild` (Obras)
    - `#FilterColonist` (Colonos)
    - `#FilterResource` (Recursos)
    - `#FilterAlert` (Alertas)
  - Enviar por linha (`HyColoniesEventLogRow.ui`): `eventType` (para escolher `Icons/Event_*.png`), `timestamp` curto (`Dia X · HH:MM`), título e detalhe.
- **Prefeitura (`HyColoniesOverview.ui` + `HyColoniesOverviewPage.java`):**
  - Expor KPIs agregados da colônia ativa (população/vagas, prédios ativos/em obra, felicidade média, alertas pendentes) e barra de abas para alternar entre Prefeitura, Prédios, Colonos, Armazém, Planta, Bandeira e Log.
- **Lista e Inspetor de Prédios (`HyColoniesBuildingList.ui` / `HyColoniesBuildingInspector.ui`):**
  - Enviar `buildingType` na linha para exibir `Icons/Building_*.png` + progresso percentual da obra (`0..100`) usando `BarTrack.png`/`BarFill.png`.
  - No inspetor, enviar lista estruturada de materiais (`materialName`, `currentQty`, `requiredQty`, `satisfied`).
- **Lista de Colonos (`HyColoniesColonistList.ui` + `ColonistListPage.java`):**
  - Enviar `role`, `healthPct` e `moodPct` por linha para mostrar `Icons/Icon_Health.png` e `Icons/Icon_Mood.png` com barras compactas.

---

## 5. Status dos testes (`./gradlew test`)

- Validação de assets e `.ui`: **100% aprovado** (103 PNGs sem semitransparência, 9-slice conferido, 0 erros de IDs/sintaxe/referências nos 13 `.ui`).
- `./gradlew test`: **120 de 121 testes passaram**. Única falha: `FlagAssetsAndBannerTest > bannerPaletteEntriesParseWithFacing()` (falha pré-existente em código Java de bandeira/paleta, sem relação com os arquivos de UI).
