# HyColonies — pack de interiores medievais

Data: 29/12/2026 (horário de Brasília).

## 1. O que foi gravado

Os 16 blueprints oficiais (`src/main/resources/Server/HyColonies/Blueprints/`) receberam interiores.
Como o código ainda não conhece móveis próprios (cama, mesa, cadeira, estante, barril, bancadas), foi gravada a **versão aplicável**: cada móvel novo virou um material que o enum já aceita.

| Móvel da proposta | Bloco gravado hoje |
|---|---|
| cama simples / cama | HAY_BALE |
| mesa | WOOD_PLANK |
| cadeira / banco | FENCE |
| estante, estante de livros, barril, armário, bancadas | CRATE |
| floreira interna | FLOWER_BED |
| tapete, mapa, vela | nada (o tapete não vira bloco sólido; mapa e vela ficariam sobre a mesa) |
| piso interno a partir do Nv2 | WOOD_PLANK no lugar de STONE_FLOOR, só dentro das salas |

A versão com os móveis de verdade está em `/workspace/hycolonies-renders/interior_draft/draft_full/` e pode ser aplicada quando o código aceitar os materiais da seção 6.

Backup de antes dos interiores: `/workspace/hycolonies-renders/blueprints_backup_pre_interior/`.

Não mudaram: footprint, altura, telhado, paredes externas, portas. As 30 portas continuam iguais e sem `:FACE`, todas na fachada sul. Nenhuma porta precisou ser virada.

## 2. Referências estudadas

Mods da busca "Medieval house" no CurseForge de Hytale. Todos são **All Rights Reserved**: só foram lidas as descrições públicas. Nenhum prefab foi baixado e nenhum asset ou estrutura foi copiado.

| Mod | Autor | O que a descrição diz do interior |
|---|---|---|
| Medieval House + Interior | Alan_Overlord | casa já com interior |
| Minor Medieval Farmer House 2 | m4loon | mobiliada, feita à mão |
| Minor Medieval House 1 | m4loon | mobiliada, feita à mão |
| Medieval Cottage Home | FatalTrouble | todas as bancadas e sótão de estoque |
| Medieval Bakehouse | Berris_ | dois quartos, cozinha, toda decorada |
| Medieval Style House #2 (Red/Blue) | Drakortha_ | térreo com sala grande e 2 cômodos; andar de cima com quarto/escritório |
| Medieval fantasy House | Predatorias | térreo com sala, cozinha, terraço e forja; 2º andar com quartos e banheiro |
| Medieval Hotel | Berris_ | cerca de 3 andares e 10 quartos |
| Medieval House with Tower | — | "nada dentro, só piso" |
| Demais (tavern house, gatehouse, Skuffy, simple, Glymera) | vários | foco no exterior |

As galerias disponíveis mostravam o exterior; os interiores foram entendidos pelas descrições.

Referência de função: interiores do MineColonies (estilo medievaloak), só estudo. O interior mostra para que serve o prédio e fica mais cheio conforme o nível sobe: casa ganha camas, baú, barris e carpete; construtor tem bancada, racks e baú; prefeitura tem mesa de cartografia, estantes, baús e carpetes; armazém ganha racks, barris e lanternas; lenhador tem barris e baú; entregador tem racks, baús e estante.

## 3. Princípios

1. O interior mostra a função do prédio.
2. Nv1: só o essencial. Nv2 em diante: piso de madeira, mais móveis, decoração.
3. Móvel funcional encostado na parede, corredor livre até ele.
4. Nada na frente da porta nem no caminho da porta até os móveis.
5. Não mexer em baús do armazém (a capacidade conta esses baús).

## 4. Regras por prédio

| Prédio | Nv1 | Nv2+ |
|---|---|---|
| Casa (Chalé, Sobrado, Casa em L) | cama e baú | cama, mesa, cadeira/banco, baú, estante, armário, tapete |
| Prefeitura | mesa com mapa e baú | mesa com mapa e vela, estantes de livros, cadeiras, tapete, barris |
| Cabana do Construtor | bancada | bancada do construtor, estante, barril, caixas, banco |
| Fazenda | baú | cama, bancada do fazendeiro, estante, barril |
| Lenhador | banco, barril | bancada de serra, estante, barril |
| Armazém | estante e barril junto às paredes | mais estantes e barris, corredor central livre, tapete no Nv4 |
| Entregador | estante, barril, caixa | estantes nas laterais, barris, caixas, banco |

## 5. Validação

- Materiais gravados: todos já existem no enum.
- Blocos por nível continuam crescendo de um nível para o seguinte nos 16 arquivos.
- Baús do armazém: 3, 6, 10, 22 nos dois armazéns, sem mudança.
- Portas: 30, iguais às de antes.
- Nada mudou acima de y=1: telhado e andares superiores intactos. No piso (y=0) só houve troca de STONE_FLOOR por WOOD_PLANK dentro das salas.
- Caminho: flood a partir das portas e das entradas, comparando com a base. Depois dos ajustes não sobrou móvel novo sem acesso, fora salas que já eram fechadas na base (Oficina do Construtor Nv4, Posto do Entregador Nv4 e a fileira norte dos armazéns Nv3/Nv4). Nessas salas o acesso já não existia antes dos interiores.
- `validate_roofs.py`: OK, 16/16.
- Gradle completo: 164 testes, 0 falhas.

## 6. Pedidos ao código

Adicionar ao `BlueprintMaterial` (e ao `NativeBlockPalette`) os materiais abaixo. `FACE` = direção para onde a frente do móvel aponta; sem sufixo = sul.

| Enum | Id vanilla | Alternativa | Tamanho (FACE sul) | Uso |
|---|---|---|---|---|
| BED_CRUDE | Furniture_Crude_Bed | Furniture_Kweebec_Bed | 1x2, ocupa (0,0) e (0,-1) | cama do Nv1 |
| BED | Furniture_Village_Bed | Furniture_Tavern_Bed | 1x2, ocupa (0,0) e (0,-1) | cama Nv2+ |
| TABLE | Furniture_Village_Table | Furniture_Tavern_Table | 2x2, (0,0),(1,0),(0,1),(1,1) | mesa |
| CHAIR | Furniture_Village_Chair | Furniture_Tavern_Chair | 1x1 | cadeira |
| STOOL | Furniture_Village_Stool | Furniture_Crude_Stool | 1x1 | banco |
| SHELF | Furniture_Village_Shelf_Full | Furniture_Tavern_Shelf | 1x1, encostada na parede | estante |
| BOOKCASE | Furniture_Village_Bookcase | Furniture_Bookshelf_Single | 1x1, alta | estante de livros |
| BARREL | Furniture_Tavern_Barrel | Furniture_Ancient_Barrel | 1x1 | barril |
| WARDROBE | Furniture_Village_Wardrobe | Furniture_Tavern_Wardrobe | 2x1, (0,0) e (-1,0) | armário |
| BUILDER_BENCH | Bench_Builders | Bench_WorkBench | 2x1, (0,0) e (-1,0) | bancada do construtor |
| WORKBENCH | Bench_WorkBench | Bench_Builders | 2x1 | bancada de trabalho |
| SAW_BENCH | Bench_Lumbermill | Bench_WorkBench | 2x1 | bancada de serraria |
| FARM_BENCH | Bench_Farming | Bench_WorkBench | 2x1 | bancada do fazendeiro |
| MAP | Deco_Map | Deco_Book_Pile_Small | 1x1, sobre a mesa (y+1) | mapa da prefeitura |
| RUG | Plant_Moss_Rug_Red | Plant_Moss_Rug_Green | 1x1, pisável | tapete |
| CANDLE | Furniture_Tavern_Candle | Furniture_Crude_Candle | 1x1, sobre mesa | luz |
| PLANTER | Furniture_Village_Planter | Furniture_Village_Pot | 1x1 | floreira interna |

Também:

- Aceitar `:FACE` (N/E/S/W) nesses móveis e girar o modelo e o espaço ocupado junto.
- Se o motor colocar só o bloco âncora, reservar as células extras do tamanho acima, para outro bloco não nascer dentro do móvel.
- RUG precisa ser pisável, não pode bloquear caminho.
- Cama funcional (colono dormir) só se o sistema de sono existir; até lá a cama é decorativa.

Quando esses materiais existirem:

```
cd /workspace/hycolonies-renders/interior_draft
python3 gen_interior.py --src /workspace/hycolonies/src/main/resources/Server/HyColonies/Blueprints --out draft_full --mode full
```

Hoje a origem certa para regerar é o backup pré-interior, porque os oficiais já têm a versão aplicável:

```
python3 gen_interior.py --src /workspace/hycolonies-renders/blueprints_backup_pre_interior --out draft_full --mode full
```

## 7. Imagens

- `/workspace/hycolonies-renders/v7_interior/contact_sheet.png` — todos os prédios, antes e depois, Nv1 e Nv4 (versão gravada).
- `/workspace/hycolonies-renders/v7_interior/interior_pack.png` — proposta com móveis próprios, Nv1 e Nv4.
- `/workspace/hycolonies-renders/v7_interior/casa_antes_depois.png` — Chalé Clássico, Nv1 a Nv4.
- `/workspace/hycolonies-renders/v7_interior/prefeitura_antes_depois.png` — Prefeitura Clássica, Nv1 a Nv4.
