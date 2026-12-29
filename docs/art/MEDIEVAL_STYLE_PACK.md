# Pack de estilo “Medieval HyColonies”

Autor: Arteiro · Data: 29/12/2026 (horário de Brasília)
Pedido do Rômulo: “Quero nova versão nas artes das casas”, usando como referência os mods da busca “Medieval house” do CurseForge, mantendo um padrão.

Atualização 29/12/2026 (reboco e portas): renders em `/workspace/hycolonies-renders/v6_reboco/`
- `contact_sheet.png` — todos os prédios no nível 4: antes (tábuas) e depois (reboco + porta)
- `antes_depois_casa_chale.png` — Chalé Clássico, 4 níveis, antes x depois
- `destaque_casas_prefeituras.png` — casas e prefeituras no nível 4, lado a lado
- `destaque_portas.png` — portas de perto em 4 prédios

Pranchas e renders da versão anterior: `/workspace/hycolonies-renders/v5_medieval/`
- `style_pack.png` — prancha do guia (paleta, regras, variantes, exemplo)
- `contact_sheet.png` — todos os prédios no nível 4: antes, depois (no mod) e rascunho com reboco
- `antes_depois_<predio>.png` — cada variante, 4 níveis, três linhas (antes / depois / rascunho com reboco)
- `visao_geral_nivel4_medieval.png` — visão geral do resultado aplicado

## 1. Mods e prefabs estudados

Fonte: https://www.curseforge.com/hytale/search?page=1&pageSize=20&sortBy=relevancy&search=Medieval+house (lida em 29/12/2026).
As páginas de projeto abrem pelo leitor web; o download direto das páginas cai na verificação do Cloudflare. Estudei as descrições, as licenças e as imagens de capa de cada projeto (cópias de estudo em `/workspace/medieval_research/ref_*`). Nenhum arquivo de prefab foi baixado, porque todos são **All Rights Reserved**. Nada foi copiado: só princípios.

| # | Projeto | Autor | Tipo | Licença | O que traz / o que se observa |
|---|---|---|---|---|---|
| 1 | [Medieval Tavern House](https://www.curseforge.com/hytale/prefabs/medieval-tavern-house) | Safen | Prefab | All Rights Reserved | 20×25×19, “sturdy oak blocks”. Dois corpos com empena frontal, enxaimel escuro com painéis claros, térreo de pedra, janelas altas e estreitas em pares, floreiras, telhado de duas águas íngreme. ~4,9 mil downloads. |
| 2 | [Medieval House #1](https://www.curseforge.com/hytale/prefabs/medieval-house) | Safen | Prefab | All Rights Reserved | 30×31×19. Corpo largo, telhado claro com beiral grande, montantes verticais escuros, janelas estreitas. |
| 3 | [Medieval House #2](https://www.curseforge.com/hytale/prefabs/medieval-house-2) | Safen | Prefab | All Rights Reserved | 17×20×20. Empena alta, enxaimel com painéis claros, janelas verticais. |
| 4 | [Medieval House #3](https://www.curseforge.com/hytale/prefabs/medieval-house-3) | Safen | Prefab | All Rights Reserved | 17×21×19. Empena frontal, anexo baixo com telhado próprio na entrada. |
| 5 | [Medieval House with Tower](https://www.curseforge.com/hytale/prefabs/medieval-house-with-tower) | BestNuv3 | Prefab | All Rights Reserved | Casa grande com torre, telhado vermelho, águas-furtadas, base de pedra. |
| 6 | [Medieval Gatehouse](https://www.curseforge.com/hytale/prefabs/medieval-gatehouse) | Decarubus | Prefab | All Rights Reserved | Portaria com duas torres de pedra, ameias, passagem em arco. Referência para a Prefeitura Fortificada. |
| 7 | [Medieval House + Interior](https://www.curseforge.com/hytale/prefabs/medieval-house-interior) | Alan_Overlord | Prefab | All Rights Reserved | Casa com interior; janelas iluminadas em sequência, telhado escuro. |
| 8 | [Medieval Bakehouse](https://www.curseforge.com/hytale/prefabs/medieval-bakehouse) | Berris_ | Prefab | All Rights Reserved | Padaria com chaminé alta, enxaimel, térreo de pedra com abertura de loja. |
| 9 | [Skuffy's Medieval House](https://www.curseforge.com/hytale/prefabs/skuffys-medieval-house) | Skuffy808 | Prefab | All Rights Reserved | 25×26×23. Empena muito alta, anexo lateral com telhado de palha claro, janelas com treliça. |
| 10 | [Simple Medieval House](https://www.curseforge.com/hytale/prefabs/simple-medieval-house) | homelypillow | Prefab | All Rights Reserved | Casa estreita de dois andares, empena íngreme, lanternas na fachada. |
| 11 | [Medieval Style House #2 - Red](https://www.curseforge.com/hytale/prefabs/medieval-style-house-2-red) | Drakortha_ | Prefab | All Rights Reserved | Dois andares, varanda pequena e varanda grande, telhado vermelho. |
| 12 | [Medieval Style House #2 - Blue](https://www.curseforge.com/hytale/prefabs/medieval-style-house-2-blue) | Drakortha_ | Prefab | All Rights Reserved | Mesma planta com telhado azul-ardósia (mostra a troca de cor do telhado como variante). |
| 13 | Medieval Style House #1 | Drakortha_ | Prefab | (página não abriu, 404) | Mesma série das casas #2. |
| 14 | [Minor Medieval Farmer House 2](https://www.curseforge.com/hytale/prefabs/minor-medieval-farmer-house-2) | m4loon | Prefab | All Rights Reserved | Casa de fazendeiro mobiliada, “crafted from beech log blocks”, cerca de toras, horta. |
| 15 | [Minor Medieval House 1](https://www.curseforge.com/hytale/prefabs/minor-medieval-house-1) | m4loon | Prefab | All Rights Reserved | Casa pequena mobiliada, toras de faia, cerca baixa. |
| 16 | [Medieval Hotel](https://www.curseforge.com/hytale/prefabs/medieval-hotel) | Berris_ | Prefab | All Rights Reserved | ~3 andares, 10 quartos, enxaimel claro com vigas escuras, torre pequena. |
| 17 | [Medieval Cottage Home](https://www.curseforge.com/hytale/prefabs/medieval-cottage-home) | FatalTrouble | Prefab | All Rights Reserved | Casa com bancadas e sótão, varanda coberta no térreo. |
| 18 | [Medieval fantasy House](https://www.curseforge.com/hytale/prefabs/medieval-fantasy-house) | Predatorias | Prefab | All Rights Reserved | 4 andares, sacadas, torre, base de pedra, varanda. |
| 19 | [GlymeraMedieval](https://www.curseforge.com/hytale/mods/glymeramedieval) | GlymeraCraft | Mod (geração de mundo) | All Rights Reserved | Cidade medieval infinita: casas de enxaimel com jardins, oficinas, estalagens, praças e castelos. Casas de 8 a 16 blocos, andar superior em balanço, águas-furtadas, chaminés, oriéis; cada bairro com telhado próprio (telha vermelha, escura, ardósia ou palha). Mais de 400 peças próprias. |

O Aetherhaven (`/workspace/aetherhaven-ref`) não foi usado nesta entrega.

## 2. Princípios extraídos

1. **Enxaimel com contraste forte.** Vigas escuras (montantes, travessas, diagonais) e painéis claros de reboco. É o traço mais comum nas capas.
2. **Base de pedra.** Térreo ou pelo menos a primeira fiada em pedra, separando a casa do chão.
3. **Empena frontal e telhado íngreme de duas águas**, com beiral que passa da parede.
4. **Janelas altas e estreitas**, muitas vezes em pares, sempre separadas por montante; floreiras embaixo.
5. **Chaminé de pedra** passando da cumeeira.
6. **Anexos e varandas** com telhado próprio mais baixo (entrada, alpendre).
7. **Variação por telhado, não por estrutura.** A série do Drakortha_ e os bairros do GlymeraMedieval mudam a cor do telhado (vermelho, ardósia, palha) mantendo a mesma construção.
8. **Detalhes de vida**: lanternas na fachada, cercas, hortas, caixotes.

## 3. Regras do pack (aplicadas a todos os prédios)

| Elemento | Regra | Material |
|---|---|---|
| Fundação | Primeira fiada de parede (y=1) em pedra, 1 bloco de altura; cantos e ombreiras da porta em tronco | `STONE_WALL`, `WOOD_LOG` |
| Parede (enxaimel) | Montantes e cantos em tronco; preenchimento em reboco branco (`PLASTER`). Tábuas de piso (y=0) continuam `WOOD_PLANK` | `WOOD_LOG` + `PLASTER` |
| Montantes | Um montante de tronco a cada 3 blocos ao longo da parede, além dos cantos | `WOOD_LOG` |
| Cintas | Frechal de tronco logo abaixo do beiral (não na empena) e baldrame de tronco sobre a fundação ou sobre o térreo de pedra | `WOOD_LOG` |
| Cantos | Todo encontro de duas paredes é pilar de tronco | `WOOD_LOG` |
| Janelas | `GLASS` sempre com 1 bloco de largura, nunca duas coladas; moldura de tronco dos lados e peitoril embaixo | `GLASS` + `WOOD_LOG` |
| Portas | Vão de 1×2; ombreiras e verga em tronco; um bloco `DOOR` em y=1, y=2 fica vazio porque a porta já tem 2 blocos de altura | `DOOR` (+ `WOOD_LOG`) |
| Variante pedra | Sobrado de Pedra, Prefeitura Fortificada, Galpão de Pedra: paredes de pedra com cantoneiras, molduras de janela e pilares de tronco | `STONE_WALL` + `WOOD_LOG` |
| Telhado | Sem alteração: regras de `ROOFS.md` (inclinação por prédio, FACE, cumeeira, empenas, espaço extra de Steep/Shallow) | `ROOF*`, `ROOF_SLATE*` |
| Chaminé | Sempre pedra, até acima da cumeeira | `STONE_WALL` |
| Detalhes | Floreira no chão, do lado de fora, sob janela do térreo (nível ≥ 2, até 4 por nível); lanterna perto da porta quando o nível não tem nenhuma; caixotes, cercas, hortas e caminhos originais mantidos | `FLOWER_BED`, `LANTERN` |
| Espaço reservado | `footprintWidth`, `footprintDepth` e `maxHeight` inalterados; custos `materials` por nível inalterados | — |

Pisos elevados de `STONE_FLOOR` (passarela da Prefeitura Fortificada, y=4) não são tratados como parede e ficaram intactos.

## 4. Paleta de ids

| Material do blueprint | Id vanilla | Uso no pack | No enum? |
|---|---|---|---|
| `STONE_FLOOR` | `Rock_Stone_Cobble` | piso | sim |
| `STONE_WALL` | `Rock_Stone_Brick` | fundação, paredes de pedra, chaminé | sim |
| `WOOD_LOG` | `Wood_Oak_Trunk` | vigas, montantes, cantos, molduras | sim |
| `WOOD_PLANK` | `Wood_Softwood_Planks` | pisos de tábua e detalhes; era o preenchimento do enxaimel antes do reboco | sim |
| `ROOF`, `ROOF_STEEP`, `ROOF_SHALLOW`, `ROOF_FLAT` | `Wood_Softwood_Roof*` | telhado de madeira | sim |
| `ROOF_SLATE*` | `Rock_Slate_Brick_Roof*` | telhado de ardósia | sim |
| `GLASS` | `Furniture_Village_Window` | janela | sim |
| `LANTERN` | `Deco_Lantern` | lanterna | sim |
| `FLOWER_BED` | `Plant_Flower_Bushy_Yellow` | floreira | sim |
| `PLASTER` | `Soil_Clay_Smooth_White` | reboco claro do enxaimel (aplicado) | sim |
| `DOOR` | `Furniture_Tavern_Door` | porta nos vãos de 1×2 (aplicado) | sim |

Alternativas conferidas no catálogo, se o bot principal preferir: `Soil_Clay_Smooth_Yellow` (reboco bege) e `Wood_Village_Wall_White_Full` (parede de vila branca que já traz a moldura de madeira na textura; nesse caso os montantes de tronco poderiam ser reduzidos).

Porta: ver seção 10.

## 5. Variantes de estilo de cidade (mesmo padrão)

- **Carvalho e reboco (padrão):** casas, Prefeituras clássica e com pátio, oficinas, fazendas, serraria, entregador. Telhado de madeira, enxaimel sobre fundação de pedra.
- **Pedra:** Sobrado de Pedra, Prefeitura Fortificada, Galpão de Pedra. Paredes de pedra com cantoneiras e molduras de tronco; telhado de ardósia.
- **Ardósia:** só troca o telhado para cinza-azulado (já usado nos prédios de pedra e no Depósito de Obras).

## 6. O que mudou por prédio

Todos os 16 blueprints receberam o mesmo tratamento. Telhados, pisos, hortas, cercas e props ficaram como estavam.

| Blueprint | Mudança principal |
|---|---|
| `house_cottage` | Fundação de pedra no nível 1 (antes era tábua), enxaimel com montantes e cintas, molduras nas janelas, floreira na fachada. |
| `house_l_shape` | Fundação de pedra (o nível 2 usava `STONE_FLOOR` como parede; virou `STONE_WALL`), enxaimel nas duas alas, molduras, floreiras. |
| `house_manor` | Variante pedra: cantoneiras e molduras de tronco, pilares da varanda em tronco, floreiras. |
| `town_hall_classic`, `town_hall_courtyard` | Fundação de pedra, enxaimel com montantes, molduras, floreiras. |
| `town_hall_fortified` | Variante pedra: pilares de tronco nos cantos das torres e molduras; ameias e passarela mantidas em pedra. |
| `builder_hut_workshop`, `builder_hut_depot` | Fundação de pedra, enxaimel, molduras. |
| `farm_homestead`, `farm_orchard` | Fundação de pedra e enxaimel na casa da fazenda; cercas e hortas mantidas. |
| `lumber_camp_sawmill`, `lumber_camp_timberyard` | Fundação de pedra, enxaimel, molduras; pilhas de toras mantidas. |
| `warehouse_depot` | Fundação de pedra, enxaimel, molduras. |
| `warehouse_vault` | Variante pedra: cantoneiras e molduras de tronco. |
| `courier_hut_post`, `courier_hut_stables` | Fundação de pedra, enxaimel, molduras, floreiras. |

## 7. Arquivos

- Backup antes da mudança: `/workspace/hycolonies-renders/blueprints_backup_pre_medieval/`
- Rascunho compatível (só materiais do enum): `/workspace/hycolonies-renders/medieval_draft/` — **copiado para os blueprints oficiais**
- Rascunho com reboco: `/workspace/hycolonies-renders/medieval_draft_reboco/` — base da versão aplicada (seção 10)
- Backup antes do reboco: `/workspace/hycolonies-renders/blueprints_backup_pre_reboco/`
- Gerador: `/workspace/hycolonies-renders/medieval_draft/build_medieval.py` (terceiro argumento `plaster` gera a versão com reboco)
- Validador: `/workspace/hycolonies-renders/medieval_draft/validate_medieval.py` (cópia do `validate_roofs.py`, comparando com o backup)

## 8. Validação

- `validate_medieval.py`: 16/16 OK. Footprint, altura máxima, custos, progressão de blocos e baús, nenhuma janela colada, geometria de telhado (Steep/Shallow) correta. 46 avisos de rampa apontando para parede, os mesmos 46 que já existiam antes (só mudou o material da parede em 5 deles).
- Gradle `test --rerun-tasks`: 143 testes, 0 falhas.
- `validate_blueprints.py` é o validador antigo (07:26) e não conhece o formato `MATERIAL:FACE`; por isso acusa os telhados direcionais. Não serve para esta versão.

## 9. Pedidos ao bot principal

1. Adicionar ao `BlueprintMaterial` e ao `NativeBlockPalette` o material **`PLASTER` = `Soil_Clay_Smooth_White`** (fallback `Soil_Clay_Smooth_Yellow`). Com ele eu troco os blueprints oficiais pela versão `medieval_draft_reboco`, que é a que mais se parece com as referências.
2. Opcional: `DOOR` = `Furniture_Tavern_Door`.
3. Reinstalar o JAR no Odyssey quando for conveniente, para eu tirar prints no jogo dos prédios com o pack.

## 10. Reboco e portas (aplicado nos 16 oficiais)

### Reboco
- O preenchimento do enxaimel passou de `WOOD_PLANK` para `PLASTER` (`Soil_Clay_Smooth_White`): 466 blocos nos 4 níveis dos 16 prédios.
- Troncos, cintas, fundação de pedra, molduras, floreiras, pisos de tábua (y=0) e telhados ficaram como estavam.
- Variantes de pedra (Sobrado de Pedra, Prefeitura Fortificada, Galpão de Pedra) continuam com parede de pedra em todos os andares. Não há andar de cima em enxaimel nelas, e trocar pedra por reboco tiraria a identidade da variante. Elas ganham só a porta.

### Portas — decisão
- **Um bloco `DOOR` por vão, em y=1; y=2 fica vazio.** No catálogo 0.8.3, a `Furniture_Tavern_Door` tem hitbox `Door` de Y 0 a 2 e modelo de 64 unidades de altura (2 blocos). Dois blocos `DOOR` empilhados criariam duas portas, a de cima indo até y=4.
- **Orientação:** todos os 30 vãos escolhidos ficam em paredes norte-sul e abrem para o sul (+Z). `DOOR` sem `:FACE` usa a rotação nativa 0, que é justamente o sul (S=0). Por isso as portas foram gravadas como `DOOR` simples.
- Motivo de não usar `DOOR:S`: o teste `RoofFacingAndToolIdsTest.shippedBlueprintsLoadWithValidRoofFacings` falha com qualquer `:FACE` fora de peça de telhado (“facing on non-roof DOOR”). Como o Java não pode ser alterado por mim, ficou `DOOR` sem sufixo, com o mesmo resultado visual. Se um dia houver porta virada para N/E/W, o Codeiro precisa liberar `:FACE` em `DOOR` nesse teste.
- `DOOR` não conta como parede na detecção de entradas, então o vão continua sendo reconhecido como porta.

### Onde entraram portas (30)
| Blueprint | Níveis e posição (x, z) |
|---|---|
| `town_hall_classic` | L1 (6,7), L2 (6,9). L3/L4 têm entrada larga (3 blocos), sem porta |
| `town_hall_courtyard` | L1 (6,5), L2 (6,4). Demais aberturas são passagens largas ou do pátio |
| `town_hall_fortified` | L1 (6,8), L2 (6,9). L3/L4 têm portão largo |
| `house_cottage` | L1–L4 (4,6). A abertura do alpendre (L3) ficou aberta |
| `house_l_shape` | L2–L4 (5,4). L1 tem vãos irregulares, sem porta |
| `house_manor` | L1–L4 (4,6) |
| `builder_hut_workshop` | L2 (3,4), L3 (3,5). L4 (3,5) tem cerca em y=2, não é porta |
| `builder_hut_depot` | L2 (4,3) |
| `farm_homestead` | L1 (5,3), L2 (5,4) |
| `lumber_camp_timberyard` | L1 (4,5), L2–L4 (3,5) |
| `warehouse_depot` | L3 (5,8), L4 (5,9), porta do alpendre |
| `warehouse_vault` | L4 (5,9), porta do alpendre |
| `courier_hut_post` | L1 (4,5) |
| `farm_orchard`, `lumber_camp_sawmill`, `courier_hut_stables` | sem porta: só cercas, portões de cerca ou galpões abertos |

Ficaram abertos: entradas largas (2+ blocos), portões de cerca, pilhas de toras e passagens de galpão.

### Validação
- `v6_reboco/validate_reboco.py` (base do `validate_roofs.py`): 16/16 OK. Só mudaram `WOOD_PLANK`→`PLASTER` (466) e `AIR`→`DOOR` (30). Telhados idênticos célula a célula, footprint, altura e custos iguais, progressão de blocos e baús OK, toda porta com ombreiras e com y=2 livre. 46 avisos de rampa apontando para parede, os mesmos de antes.
- Gradle `cleanTest test --rerun-tasks`: 155 testes, 0 falhas (a suíte cresceu desde os 147).

### Arquivos desta etapa
- Gerador: `/workspace/hycolonies-renders/v6_reboco/apply_reboco.py`
- Renders: `/workspace/hycolonies-renders/v6_reboco/make_renders.py` (usa `render_lib.py` com desenho de porta)


## 11. Direção baseada no town square (referência principal para prédios futuros)

A partir de 29/12/2026, o prefab de código aberto `town_square.json` (documentado em `docs/art/TOWN_SQUARE_STUDY.md`) passa a ser a **referência principal de direção de arte** do HyColonies — não só para paredes, mas para paleta, janelas, telhados, proporções, composição e calçamento.

### O que adotamos do town square
1. **Paleta em 4 camadas:** base cinza-pedra mesclada (`STONE_BRICK` + `STONE_COBBLE` + variantes `_MOSSY`), corpo superior em reboco creme com enxaimel (`PLASTER_TIMBER`), madeira estrutural escura/média (`WOOD_LOG`, `WOOD_BEAM`, `WOOD_BRANCH`) e acentos quentes (telhados, tochas/lanternas, banners e flores). Quando entrarem no enum: telhados `Redwood`, vigas `Goldenwood` e acento `Runic_Teal` em torres Nv4.
2. **Hierarquia de janelas por andar:**
   - **Térreo:** janelas `2×2` ou `1×2` emolduradas em pedra/madeira, com peitoril (`WOOD_HALF:TOP` ou `STAIRS_STONE:*_INV`) e floreiras (`PLANTER`) na base.
   - **2º andar (enxaimel):** ritmo regular com janelas `1×2` (`GLASS`) separadas por montantes (`WOOD_LOG` / `WOOD_BEAM`), nunca coladas.
   - **Frontão / sótão:** aberturas `1×1` ou em arco pequeno sob o beiral.
   - **Orientação:** `GLASS` (Village_Window) orienta-se pela parede; quando usar `:FACE`, usar `N/S` em paredes ao longo de X e `E/W` em paredes ao longo de Z.
3. **Movimento de fachada sem cara de bloco cheio:** cinta horizontal de tronco entre andares (`WOOD_LOG:X/Z`), pilares finos (`WOOD_BEAM`, `STONE_WALL_THIN`), mãos-francesas (`WOOD_BRANCH`), mísulas invertidas (`STAIRS_WOOD:*_INV`, `STAIRS_STONE:*_INV`) e beiral vazado (`ROOF_HOLLOW`).
4. **Silhueta e telhados:** coberturas íngremes (`ROOF`), empenas marcadas, beiral encostado sem fresta no telhado principal e quebra de planos longos em níveis altos (Nv3–Nv4).
5. **Desgaste e vida assimétricos:** base com ~25–35% de pedra com musgo (`STONE_BRICK_MOSSY`, `STONE_COBBLE_MOSSY`), trepadeiras (`VINE_WALL`, `VINE_HANG`) em 1–2 pontos assimétricos, `MOSS_RUG`, `BUSH`, `FERN` e `GRASS_TALL` nos cantos mortos (sempre livres de portas e caminhos).
6. **Chão e calçamento orgânico:** nas bordas externas livres do footprint, mesclar pedra, `SLAB_STONE` e vegetação rasteira em vez de retângulos rígidos.

### O que é adaptação nossa (regras do HyColonies)
- **Escala compacta:** o town square mede 84×60×51; nossos prédios têm footprints de 9×9 a 15×15 e precisam caber confortavelmente em colônias jogáveis mantendo o mesmo ritmo em escala reduzida.
- **Progressão Nv1 → Nv4:** Nv1 nasce rústico (menos adornos, base simples, poucas trepadeiras) e evolui até o Nv4 rico (enxaimel completo, mísulas, vigas finas, floreiras, musgo e iluminação de fachada).
- **Regras obrigatórias de jogabilidade:** toda entrada mantém **pelo menos 3 blocos livres de altura** (sem pórticos de tronco nem `STAIRS_STONE` na frente da porta); folhagem nunca bloqueia porta, caminho, cama ou móvel; nenhuma janela existente é removida sem substituição nem se reduz a iluminação interna.
- **Iluminação de fachada:** na ausência de lanterna de parede vanilla, usamos `WALL_LANTERN:FACE` (`Wood_Torch_Wall`) na parede acima do beiral da entrada e abaixo da janela superior.
- **Variação entre estilos:** variantes de pedra (`house_manor`, `town_hall_fortified`, `warehouse_vault`) preservam o corpo em pedra e aplicam o movimento via mescla de pedras, `STONE_WALL_THIN`, mísulas de pedra, janelas emolduradas e trepadeiras — sem virar enxaimel.
