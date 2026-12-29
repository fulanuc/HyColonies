# Backlog de assets do HyColonies

Autor: Arteiro · Data: 29/12/2026, ~07:10 (horário de Brasília)

Levantado lendo (sem editar) o código e os recursos em `/workspace/hycolonies/src/main`, e os renders em `/workspace/hycolonies-renders/`.

Prioridades: **P0** = o mod já usa e está com visual provisório/emprestado, ou falta para a leitura básica; **P1** = importante para a identidade visual; **P2** = melhoria posterior.

Caminhos são relativos a `src/main/resources/`. Os ids e caminhos marcados **(ligação)** precisam ser apontados pelo bot de código.

## O que o mod já referencia hoje

| Item | Onde | Estado atual |
|---|---|---|
| City Canes T1–T4 | `Server/Item/Items/HyColonies/HyColonies_City_Cane_T{1..4}.json` | Ícone, modelo e textura **vanilla de cajado de madeira** (`Icons/ItemsGenerated/Weapon_Staff_Wood.png`, `Items/Weapons/Staff/Wood.blockymodel`, `Items/Weapons/Staff/Wood_default.png`). As 4 são visualmente iguais. |
| Colono | `Server/NPC/Roles/HyColonies/HyColonies_Colonist.json` | `Appearance: "Kweebec_Rootling"` para todos; sem diferença por profissão. |
| Profissões | `core/WorkerRole.java` | FARMER, MINER, LOGGER, SMITH, GUARD, COURIER, MERCHANT, BUILDER. |
| Prédios | `Server/HyColonies/Blueprints/` | 6 tipos × variantes, 4 níveis: Prefeitura (3 variantes), Casa (3), Cabana do Construtor (2), Fazenda (2), Acampamento de Lenhador (2), Armazém (2). **Novo às 07:03:** Cabana do Entregador (`courier_hut_post`, `courier_hut_stables`, 9×9×8). |
| Materiais de blueprint | `core/building/BlueprintMaterial.java` | 14 materiais abstratos, mapeados para blocos vanilla em `SettlementBuilder`. |
| Baús do Armazém | `hytale/HytaleWarehouseChestBridge.java` | Usa baús vanilla (`Furniture_Crude_Chest` e candidatos). |
| Fogueira de encontro | `hytale/NightGatheringController.java`, material `CAMPFIRE` | Fogueira vanilla (`Furniture_Crude_Campfire` e candidatos). |
| Bancada do construtor, placas de prédio | — | **Não existem** como bloco/item no mod hoje. |
| Telas | `Common/UI/Custom/Pages/` | Overview, Placement, BuildingList + Row, BuildingInspector, ColonistList + Row, ColonistInspector. Painel escuro azul, sem ícones. Não há tela própria de Prefeitura, Armazém ou pedidos. |
| Balões de pedido | `core/colonist/ColonistBubble.java` (novo às 07:03) | Tipos: MISSING_MATERIAL, MISSING_TOOL, HUNGRY, WAITING_DELIVERY, CARRYING_DELIVERY. Previsto para aparecer via Nameplate (só texto). |

Renders usados como base (outro bot): `/workspace/hycolonies-renders/prefeitura.png`, `casa.png`, `cabana_do_construtor.png`, `fazenda.png`, `serraria.png`, `armazem.png`, `visao_geral_nivel4.png`. Há também `/workspace/hycolonies-renders/blueprints_backup_2026-12-29/` (cópia dos blueprints antes das mudanças das 07:03). Os renders ainda não mostram a Cabana do Entregador.

## 1. City Canes

| Prio | Asset | Tamanho | Caminho previsto |
|---|---|---|---|
| P0 | Ícone City Cane T1 | 64×64 PNG | `Common/Icons/ItemsGenerated/HyColonies_City_Cane_T1.png` |
| P0 | Ícone City Cane T2 | 64×64 PNG | `Common/Icons/ItemsGenerated/HyColonies_City_Cane_T2.png` |
| P0 | Ícone City Cane T3 | 64×64 PNG | `Common/Icons/ItemsGenerated/HyColonies_City_Cane_T3.png` |
| P0 | Ícone City Cane T4 | 64×64 PNG | `Common/Icons/ItemsGenerated/HyColonies_City_Cane_T4.png` |
| P1 | Modelo + textura T1–T4 | .blockymodel (props, 32 un/bloco) + textura 64×64 ou 128×64 | `Common/Items/HyColonies/CityCane/CityCane_T{n}.blockymodel`, `CityCane_T{n}_Texture.png` |

**(ligação)** Trocar `Icon`, `Model` e `Texture` nos 4 JSON de item. É arquivo de asset, mas o bot de código deve saber da mudança. Manter `PlayerAnimationsId: "Staff"`.

## 2. Colonos por profissão

| Prio | Asset | Tamanho | Caminho previsto |
|---|---|---|---|
| P0 | Estudo: o Kweebec aceita attachments/cosméticos? | — | precisa de `Server/Models/**/Kweebec*.json` do `Assets.zip` |
| P1 | Aparência por profissão (8 profissões + morador) | JSON de modelo | `Server/Models/HyColonies/HyColonies_Colonist_<Profissao>.json` |
| P1 | Roles por profissão (se precisar de role separado) | JSON de role | `Server/NPC/Roles/HyColonies/HyColonies_Colonist_<Profissao>.json` |
| P1 | Acessórios próprios (chapéu de palha, capacete, mochila...), se os cosméticos nativos não bastarem ou não servirem no Kweebec | .blockymodel + textura 64×64/128×64 | `Common/Cosmetics/HyColonies/...` ou `Common/NPC/HyColonies/...` |
| P1 | Emblemas de profissão para UI | 32×32 PNG | `Common/UI/Custom/Pages/Icons/HyColonies_Role_<Profissao>.png` |
| P2 | Ícones de modelo (retrato) por profissão | 128×128 PNG | `Common/Icons/ModelsGenerated/HyColonies_Colonist_<Profissao>.png` |

**(ligação)** Escolher aparência/role conforme `ColonistRecord.role` no spawn (`ColonyEntityManager`).

## 3. Blocos e móveis da colônia

| Prio | Asset | Tamanho | Caminho previsto |
|---|---|---|---|
| P1 | Bancada do construtor (bloco-móvel, abre pedidos de obra) | modelo em 1×1 ou 2×1 blocos; textura 64×64/128×128; ícone 64×64; hitbox JSON | `Server/Item/Items/HyColonies/HyColonies_Builder_Bench.json`, `Common/Blocks/HyColonies/BuilderBench/*`, `Server/Item/Block/Hitboxes/HyColonies/HyColonies_Builder_Bench.json`, `Common/Icons/ItemsGenerated/HyColonies_Builder_Bench.png` |
| P1 | Placa de prédio (uma base + ícone por tipo, ou placa com texto) | 1×1 bloco; textura 64×64; ícone 64×64 | `Server/Item/Items/HyColonies/HyColonies_Building_Sign*.json`, `Common/Blocks/HyColonies/BuildingSign/*` |
| P1 | Baús do Armazém (visual próprio, 4 níveis de acabamento opcional) | 1×1; textura 64×64/128×64; ícone 64×64 | `Server/Item/Items/HyColonies/HyColonies_Warehouse_Chest*.json`, `Common/Blocks/HyColonies/WarehouseChest/*` |
| P2 | Fogueira de encontro (visual próprio, com bancos) | 1×1 ou 2×2; textura 64×64 | `Server/Item/Items/HyColonies/HyColonies_Gathering_Campfire.json`, `Common/Blocks/HyColonies/Campfire/*` |
| P2 | Estandarte da colônia | 1×2 | `Common/Blocks/HyColonies/Banner/*` |

**(ligação)** Registrar os blocos novos e, se forem colocados pelos blueprints, criar materiais novos em `BlueprintMaterial` e no mapeamento do `SettlementBuilder`. Interação de uso (abrir UI) também é código.

## 4. Telas de UI

| Prio | Asset | Tamanho | Caminho previsto |
|---|---|---|---|
| P1 | Tema visual HyColonies (moldura de madeira 9-slice, fundo, botões) | moldura ~48×48 com `Border` 12–16; botões ~32×32 | `Common/UI/Custom/HyColonies/Theme/*.png`, `Common/UI/Custom/HyColoniesStyles.ui` |
| P1 | Restyle: lista de prédios | tela 820×640 (atual) | `Common/UI/Custom/Pages/HyColoniesBuildingList.ui`, `HyColoniesBuildingRow.ui` |
| P1 | Restyle: inspetor de prédio | 820×640 | `Common/UI/Custom/Pages/HyColoniesBuildingInspector.ui` |
| P1 | Restyle: lista e inspetor de colonos | atuais | `HyColoniesColonistList.ui`, `HyColoniesColonistRow.ui`, `HyColoniesColonistInspector.ui` |
| P1 | Ícones de prédio para as listas | 48×48 PNG (7 tipos) | `Common/UI/Custom/Pages/Icons/HyColonies_Bld_<Tipo>.png` |
| P1 | Tela da Prefeitura (abas) | ~1000×680 | `Common/UI/Custom/Pages/HyColoniesTownHall.ui` (ainda não existe) |
| P2 | Tela do Armazém (estoque) | ~900×640 | `Common/UI/Custom/Pages/HyColoniesWarehouse.ui` (ainda não existe) |
| P2 | Tela de pedidos / prancheta | ~900×640 | `Common/UI/Custom/Pages/HyColoniesRequests.ui` (ainda não existe) |
| P2 | Restyle: Overview e Placement | atuais | `HyColoniesOverview.ui`, `HyColoniesPlacement.ui` |
| P2 | Ícones dos balões de pedido (5 tipos) | 32×32 | `Common/UI/Custom/Pages/Icons/HyColonies_Bubble_<Tipo>.png` |
| P2 | Barras de progresso com moldura | 8×8 ou 16×16 (9-slice) | `Common/UI/Custom/Pages/HyColoniesBar*.png` |

**(ligação)** Telas novas (Prefeitura, Armazém, pedidos) precisam de classe Java. Ícones nas linhas precisam que o Java preencha `Background`/`TexturePath` por linha. Mudar só o visual dos `.ui` existentes não exige código, desde que os ids `#...` usados pelo Java continuem iguais.

## 5. Prédios (blueprints, 4 níveis)

Propostas ficam em `docs/art/blueprints_propostas/` (não sobrescrever os atuais) com render antes/depois usando o `render.py` de `/workspace/hycolonies-renders/`.

| Prio | Prédio | Pegada / altura | Variantes | Meta visual |
|---|---|---|---|---|
| P0 | Prefeitura | 13×13 / 11 | classic, courtyard, fortified | Torre central com sino/estandarte; telhado de duas águas; deixar de parecer caixa com pirâmide |
| P0 | Casa | 9×9 / 9 | cottage, l_shape, manor | Duas águas + chaminé; sobrado com 2º pavimento |
| P1 | Cabana do Construtor | 9×9 / 8 | workshop, depot | Galpão aberto, telhado de uma água, andaime, tábuas |
| P1 | Fazenda | 11×11 / 7 | homestead, orchard | Celeiro com telhado alto, feno, espantalho (já é o mais distinto) |
| P1 | Acampamento de Lenhador | 11×11 / 8 | sawmill, timberyard | Abrigo aberto, pilhas de toras, serra |
| P1 | Armazém | 11×11 / 9 | depot, vault | Porta larga dupla, lanternim, caixotes |
| P2 | Cabana do Entregador (nova) | 9×9 / 8 | post, stables | Posto com placa/caixa de entregas, estábulo |
| P2 | Variantes por estilo de cidade | mesmas pegadas | — | Medieval, Kweebec, Deserto, Nórdico (troca de materiais/cores) |

**(ligação)** Novos materiais (escada/laje de telhado, vidro, lã/tecido colorido, outras madeiras, neve) exigem mudança em `BlueprintMaterial` + `SettlementBuilder` + cores do preview. Variantes por estilo exigem escolha de variante por colônia no código.

## Ordem sugerida

1. Ícones das City Canes T1–T4 (P0, rápido e muito visível).
2. Confirmar aparência do Kweebec (P0 para os colonos).
3. Propostas de Prefeitura e Casa (P0), depois os outros prédios.
4. Tema de UI + ícones de prédio/profissão (P1).
5. Bancada, placas e baús (P1).
6. Modelos 3D das Canes, telas novas, estilos de cidade (P1/P2).
