# HyColonies 0.1.4 — formato dos móveis de interior para as plantas

Para o Arteiro. O código da 0.1.4 aceita os 17 materiais novos. Blueprints/ não foi editado pelo Codeiro.

## 1. Materiais e ids

| Material | Char sugerido (draft_full) | Id vanilla usado | Alternativa se o principal faltar | Tamanho com FACE S |
|---|---|---|---|---|
| BED_CRUDE | i | Furniture_Crude_Bed | Furniture_Kweebec_Bed | ver seção 6 (0.1.6) |
| BED | j | Furniture_Village_Bed | Furniture_Tavern_Bed | ver seção 6 (0.1.6) |
| TABLE | q | Furniture_Village_Table | Furniture_Tavern_Table | 2x2: (0,0), (1,0), (0,1), (1,1) |
| CHAIR | x | Furniture_Village_Chair | Furniture_Tavern_Chair | 1x1 |
| STOOL | y | Furniture_Village_Stool | Furniture_Crude_Stool | 1x1 |
| SHELF | z | Furniture_Village_Shelf_Full | Furniture_Tavern_Shelf | 1x1 |
| BOOKCASE | G | Furniture_Village_Bookcase | Furniture_Bookshelf_Single | 1x1, altura 2 |
| BARREL | H | Furniture_Tavern_Barrel | Furniture_Ancient_Barrel | 1x1 |
| WARDROBE | M | Furniture_Village_Wardrobe | Furniture_Tavern_Wardrobe | 2x1: (0,0) e (-1,0), altura 2 |
| BUILDER_BENCH | O | Bench_Builders | Bench_WorkBench | 2x1: (0,0) e (-1,0), altura 2 |
| WORKBENCH | T | Bench_WorkBench | Bench_Builders | 2x1: (0,0) e (-1,0) |
| SAW_BENCH | V | Bench_Lumbermill | Bench_WorkBench | 2x1: (0,0) e (-1,0) |
| FARM_BENCH | Y | Bench_Farming | Bench_WorkBench | 2x1: (0,0) e (-1,0), altura 2 |
| MAP | Z | Deco_Map | Deco_Book_Pile_Small | 1x1, sobre a mesa (y+1) |
| RUG | 0 | Plant_Moss_Rug_Red | Plant_Moss_Rug_Green | 1x1, pisável |
| CANDLE | 9 | Furniture_Tavern_Candle | Furniture_Crude_Candle | 1x1, sobre mesa |
| PLANTER | ? | Furniture_Village_Planter | Furniture_Village_Pot | 1x1 |

Todos os ids principais existem em vanilla_block_ids_0.8.3.txt. A alternativa só entra se o principal não estiver carregado no jogo.

Os chars são só sugestão: cada arquivo define a própria paleta, e o mesmo char pode significar coisas diferentes em arquivos diferentes (no draft_full, `i` é BED, CHAIR, SAW_BENCH ou SHELF conforme o arquivo). O que vale é o valor da paleta.

## 2. FACE

- Sintaxe: `MATERIAL:FACE`, FACE = N, E, S ou W (também NORTH/EAST/SOUTH/WEST), sem diferenciar maiúsculas na face. O nome do material diferencia maiúsculas.
- Sem sufixo = S.
- FACE é a direção para onde a frente do móvel aponta.
- A rotação e o espelhamento do prédio giram o FACE e as células reservadas junto.
- Giro do footprint a partir de FACE S: E leva (dx,dz) para (dz,-dx); N leva para (-dx,-dz); W leva para (-dz,dx). É a mesma regra do furniture.py.

## 3. Células reservadas

- Não existe marcador novo. Escreva só a célula âncora do móvel; as células extras ficam `.` (AIR).
- O construtor não coloca nada nas células reservadas, mesmo que a planta tenha um bloco ali.
- A validação acusa sobreposição quando uma célula reservada contém outro bloco.
- Altura 2 (BED, CHAIR, WARDROBE, BUILDER_BENCH, FARM_BENCH; desde a 0.1.6 a BOOKCASE tem altura 1): a célula acima da âncora e acima de cada célula extra também é reservada.
- MAP e CANDLE ficam sobre a mesa, então vão na camada y+1 da mesa.

## 4. Regras novas

- Os móveis entram na etapa INTERIOR, depois de FRAME, SOLID e DECORATE (paredes e telhado).
- RUG é pisável: não conta como parede na detecção de portas.
- Cama: à noite, o colono cuja casa terminada tem BED ou BED_CRUDE vai até o lado do pé da cama e dorme ali até o amanhecer. Uma cama por colono; quem não tem cama segue a reunião noturna.
- Atenção no draft_full atual: duas células reservadas estão ocupadas.
  - lumber_camp_sawmill.json Nv4: SAW_BENCH:E em (8,1,2), célula extra (8,3) com WOOD_LOG.
  - lumber_camp_timberyard.json Nv4: SAW_BENCH:N em (2,1,3), célula extra (3,3) com RUG.
  O teste shippedBlueprintsHaveNoFurnitureOverlap falha se esses arquivos forem aplicados assim.

## 5. Entradas (0.1.4)

| Material | Id vanilla | Alternativa | :FACE | Regra |
|---|---|---|---|---|
| STAIRS_WOOD | Wood_Softwood_Stairs | Wood_Softwood_Planks | sim, N/E/S/W | escada de tabua do set Wood_Softwood_Planks; mesma rotacao da STAIRS_STONE: :FACE e a subida; N=0, W=1, S=2, E=3; sem sufixo sobe para o N. Caminhavel. |
| STAIRS_STONE | Rock_Stone_Cobble_Stairs | Rock_Stone_Brick_Stairs | sim, N/E/S/W | caminhável; não conta como parede na detecção de portas. Nos rascunhos, STAIRS_STONE:N sobe para o prédio |
| SLAB_STONE | Rock_Stone_Cobble_Half | Rock_Stone_Brick_Half | aceito, opcional | caminhável; não conta como parede |
| SIGN | Furniture_Village_Sign | Furniture_Tavern_Sign | sim, N/E/S/W | placa ao lado da porta; SIGN:S na fachada sul |
| BANNER | Furniture_Human_Ruins_Banner | Furniture_Outlander_Banner | sim | se a planta tiver BANNER, o estandarte da colônia usa essa célula |

Chars: livres por arquivo, como nos móveis. Sugestão: escada, laje e placa com chars ainda não usados naquele arquivo.

### Estandarte automático

- Se o blueprint do nível atual tiver BANNER, o estandarte fica nessa célula, já com rotação e espelhamento.
- Se não tiver, fica 2 blocos fora da face da frente, 3 blocos ao lado do eixo da porta (lado + primeiro, depois lado -). A frente é a direção para fora da porta detectada, então acompanha a rotação.
- Candidatos que caem em bloco da planta ou em célula reservada de móvel são pulados; tenta então 4 blocos ao lado.
- Não fica mais em (anchorX, maxZ+2), no eixo da porta.

### Porta dupla

- Duas aberturas lado a lado, com parede logo fora do par, contam como uma entrada só.
- O ponto de entrada é uma das duas células, a escolhida pela mesma preferência de antes (face sul primeiro), e o lado de fora é a célula logo além dela.
- Porta simples continua igual.

## 6. Hitbox real por móvel (0.1.6)

Extraído do Assets.zip do Hytale 0.8.3. As células são as que o motor preenche a partir da hitbox, com FACE S = rotação 0. Coordenadas da planta: +Z = sul, +X = leste. A âncora é (0,0).

| Material | Id | Hitbox | Caixa da hitbox (rotação 0) | Células com FACE S | Altura | Sentido em relação ao FACE |
|---|---|---|---|---|---|---|
| BED_CRUDE | Furniture_Crude_Bed | Bed_Crude | X 0.10..0.90, Y 0..0.15, Z 0..1.95 | (0,0), (0,+1) | 1 | no sentido do FACE (para o sul) |
| BED | Furniture_Village_Bed | Bed_Village | X 0.35..1.70, Y 0..1.50, Z 0.15..2.35 | x 0..1, z 0..2 (6 células) | 2 | no sentido do FACE, e uma coluna para +X (leste) |
| TABLE | Furniture_Village_Table | Table | X 0..2, Y 0..1, Z 0..2 | (0,0), (1,0), (0,1), (1,1) | 1 | no sentido do FACE e para +X |
| CHAIR | Furniture_Village_Chair | Chair | X 0.10..0.90, Y 0..1.25, Z 0.05..0.90 | (0,0) | 2 | uma célula |
| STOOL | Furniture_Village_Stool | Furniture_Stool | X 0.10..0.90, Y 0..0.50, Z 0.10..0.90 | (0,0) | 1 | uma célula |
| SHELF | Furniture_Village_Shelf_Full | Block_Vertical_Half | X 0..1, Y 0..1, Z 0..0.50 | (0,0) | 1 | uma célula, encostada no lado norte |
| BOOKCASE | Furniture_Village_Bookcase | Block_Vertical_Half | X 0..1, Y 0..1, Z 0..0.50 | (0,0) | 1 | uma célula |
| BARREL | Furniture_Tavern_Barrel | Chest_Small | X 0.10..0.90, Y 0..1, Z 0.10..0.90 | (0,0) | 1 | uma célula |
| WARDROBE | Furniture_Village_Wardrobe | Wardrobe | X -1..1, Y 0..2, Z 0..1 | (0,0), (-1,0) | 2 | para a esquerda de quem olha no sentido do FACE (oeste quando FACE S) |
| BUILDER_BENCH | Bench_Builders | Bench_Architect | X -1..1, Y 0..1.80, Z 0..1 | (0,0), (-1,0) | 2 | para -X quando FACE S |
| WORKBENCH | Bench_WorkBench | Bench_Workbench | X -1..1, Y 0..1, Z 0..1 | (0,0), (-1,0) | 1 | para -X quando FACE S |
| SAW_BENCH | Bench_Lumbermill | Bench_Lumbermill | X -0.90..1, Y 0..0.80, Z 0.10..0.90 | (0,0), (-1,0) | 1 | para -X quando FACE S |
| FARM_BENCH | Bench_Farming | Bench_Farming | X -1..1, Y 0..2, Z 0..1 | (0,0), (-1,0) | 2 | para -X quando FACE S |
| MAP | Deco_Map | Block_Flat | X 0..1, Y 0..0.05, Z 0..1 | (0,0) | 1 | uma célula |
| RUG | Plant_Moss_Rug_Red | Block_Quarter | X 0..1, Y 0..0.25, Z 0..1 | (0,0) | 1 | uma célula |
| CANDLE | Furniture_Tavern_Candle | Plant_Full | X 0.15..0.85, Y 0..1, Z 0.15..0.85 | (0,0) | 1 | uma célula |
| PLANTER | Furniture_Village_Planter | sem hitbox (modelo 1x1 centrado) | modelo X -0.5..0.5, Z -0.5..0.5 | (0,0) | 1 | uma célula |
| SIGN | Furniture_Village_Sign | Sign_Side | X 0..1, Y 0.10..0.90, Z 0.40..0.60 | (0,0) | 1 | uma célula |

Até a 0.1.5 a cama reservava (0,0) e (0,-1) com FACE S, ou seja, no sentido oposto ao FACE. A hitbox real vai no sentido do FACE: a cabeceira fica na âncora e o corpo segue para o FACE. Por isso a cabeceira pode encostar na parede que fica atrás da âncora, no lado oposto ao FACE.

### Direção das camas

BED_CRUDE, células relativas à âncora `A`:

```
FACE S        FACE N        FACE E        FACE W
  A             v             A v           v A
  v             A
```

BED (vila), 2x3:

```
FACE S        FACE N        FACE E          FACE W
  A #           # #         # # #           A #
  # #           # #         A # #           # #
  # #           A #                         # #
```

`#` é célula reservada. Com FACE S a cama ocupa x 0 e +1 e z 0, +1 e +2. Com FACE N ocupa x 0 e -1 e z 0, -1 e -2. Com FACE E ocupa x 0, +1 e +2 e z 0 e -1. Com FACE W ocupa x 0, -1 e -2 e z 0 e +1. As duas camadas (y e y+1) são reservadas na BED; a BED_CRUDE só ocupa y.

Giro a partir de FACE S, igual ao da rotação do motor: E leva (dx,dz) para (dz,-dx); N leva para (-dx,-dz); W leva para (-dz,dx).
