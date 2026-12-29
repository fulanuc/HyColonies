# HyColonies - Entradas de destaque (ART-11)

Estado: rascunho pronto para aplicar. Os blueprints oficiais em `src/main/resources/Server/HyColonies/Blueprints/` **nao foram alterados** (SHA256 conferido).
O script le os oficiais na hora de aplicar, entao pode rodar depois da correcao de telhado e empena das Prefeituras.

## 1. Problema

As entradas eram so uma porta de 1x2, sem moldura, sem soleira marcada e sem caminho claro. Nos prints do jogo:

- `v3_21_aurelia_l2_ground.png`: o estandarte da colonia fica em pe no eixo central, bem na frente da porta da Prefeitura, e tapa parte da entrada.
- `v3_37_campina_l4_front.png` e `v3_38_campina_l4_door_close.png`: colonos amontoados na frente e entrada dificil de ler.
- `v3_42_armazem_fazenda_l4.png` e `v3_41_casa_l4_front_clean.png`: de longe a entrada quase nao se destaca.

## 2. Referencias (so estudo, nada copiado)

- **MineColonies** (medieval_oak, arquivos .nbt): casa com porta dupla e degraus/varanda na frente; armazem com escada de acesso e porta dupla emoldurada por troncos; correio com porta dupla, degraus e postes de cerca. Predios publicos tem porta mais larga, degraus e postes.
- **Vilas do Hytale (prefabs vanilla)**: a Prefeitura do Encounter tem varanda na frente da porta, laterais de pedra e postes dos lados; portas tem 2 de altura. Casa da floresta 005 tem porta dupla lado a lado e varanda com troncos. Casas costumam ter soleira ou moldura de pedra.
- **Capas de mods "Medieval house" da CurseForge** (Todos os Direitos Reservados, so olhar): varandas cobertas, degraus de pedra, frente com empena e arco de portao.

## 3. O que o motor permite hoje

`BlueprintMaterial` tem: DOOR (Furniture_Tavern_Door, aceita :FACE), PLASTER, LANTERN (Deco_Lantern), BANNER (:FACE), FLOWER_BED, FENCE, PATH, STONE_FLOOR, STONE_WALL, WOOD_LOG, WOOD_PLANK e pecas de telhado.
Nao ha escada, laje, placa, porta dupla nem poste de lanterna proprio.

Limites respeitados:

- **Deteccao de porta** (`BuildingEntrances.localDoor`): a porta precisa de parede dos dois lados. Duas portas lado a lado ou um vao de 3 nao sao detectados como porta. Por isso a versao aplicavel mantem a porta de 1 de largura e faz o destaque com moldura, portico, lanternas e estandarte.
- **Praca de spawn** (`ColonistGroundResolver.pickSpawnSpot`): fica ao sul da Prefeitura, fora do footprint. Toda decoracao nova fica dentro do footprint.
- **Estandarte automatico** (`ColonyBannerService.spot`): fica em `(anchorX, anchorY, footprint.maxZ()+2)`, ou seja, no eixo central, 2 blocos ao sul do footprint. Nenhum blueprint tinha BANNER.
- **Telhado**: o script nunca escreve peca de telhado e nunca troca uma celula que ja e telhado.
- **Fazenda**: o canteiro e a celula FARMLAND no solo, com o bloco de cima livre. O script nunca mexe em FARMLAND nem em nada acima dela.

## 4. Padrao por tipo e nivel

| Tipo | Nv1 | Nv2 | Nv3 | Nv4 |
|---|---|---|---|---|
| Casa | soleira de pedra e caminho ate a borda | soleira, caminho, lanterna ao lado | portico de tronco (pilares + verga) na frente, ou na frente da varanda existente | portico, lanternas e estandarte lateral |
| Prefeitura | soleira de pedra, caminho e uma lanterna | portico largo (vao de 3) com lanternas sob a verga e estandarte lateral | portico ou portao que ja existe, destacado, estandarte lateral | portico/portao, lanternas e estandarte lateral |
| Armazem, Construtor, Entregador | soleira de pedra e caminho de 3 | portico ou postes com lanterna, estandarte lateral | portico largo com lanternas, estandarte lateral | portico largo, lanternas e estandarte lateral |
| Fazenda e Lenhador | caminho ate a borda, sem mexer no canteiro | postes de tronco com lanterna no portao | soleira de pedra e caminho de 3 | postes com lanterna e estandarte lateral |

Pecas do padrao:

- **Soleira**: STONE_FLOOR na frente da porta.
- **Caminho**: PATH do lado de fora da soleira ate a borda sul do footprint. Largura 1 nas casas, 3 nos predios publicos a partir do Nv3.
- **Portico**: dois pilares (WOOD_LOG, ou STONE_WALL nos predios de pedra) com verga de WOOD_LOG em y=3. Predios publicos usam pilares a 2 blocos do eixo (vao de 3); casas usam 1 bloco (vao de 1, igual a porta). Se a linha logo na frente da porta estiver ocupada (varanda existente), o portico vai uma linha mais para o sul. Sem telhadinho, para nao mexer em telhado.
- **Lanternas**: LANTERN no chao ao lado da porta, ou pendurada sob a verga do portico, ou em cima de poste de tronco.
- **Estandarte do blueprint**: BANNER:S na lateral, a 2 a 4 blocos do eixo, nunca no eixo. Se o chao estiver vazio, ganha base de STONE_FLOOR. Nao e colocado ao lado de bau, caixa ou movel funcional.
- **Limpeza**: folhagem e floreiras que tapam a frente da entrada sao tiradas.
- **Verga acima da porta**: fica. Tirar a verga para abrir 3 de altura quebrava o enxaimel, entao isso nao e feito.
- **Porta**: gravada como DOOR:S (virada para o sul).

Casos especiais:

- Prefeitura classic Nv3/Nv4 ja tem varanda coberta com postes e lanternas. Recebe so o estandarte lateral dentro da varanda.
- Prefeitura fortified Nv3/Nv4 ja tem portao de pedra. Recebe estandarte lateral.
- farm_orchard Nv1, lumber_camp_sawmill Nv1 e Nv2: sem fachada de entrada, ficam como estao.

## 5. Paleta

| Uso | Material do blueprint | Bloco vanilla |
|---|---|---|
| Soleira, base de pilar e de estandarte | STONE_FLOOR | piso de pedra ja usado |
| Caminho | PATH | Soil_Pathway |
| Pilar e verga | WOOD_LOG | tronco ja usado |
| Pilar de pedra | STONE_WALL | pedra ja usada |
| Lanterna | LANTERN | Deco_Lantern |
| Estandarte | BANNER:S | Furniture_Human_Ruins_Banner |
| Floreira | FLOWER_BED | Plant_Flower_Bushy_Yellow |
| Porta | DOOR:S | Furniture_Tavern_Door |

## 6. Versoes

- **Aplicavel agora** (`entradas_draft/draft_aplicavel/`): so materiais que o enum ja aceita.
- **Completa** (`entradas_draft/draft_completa/`): igual, mais degraus `STAIRS_STONE:N` na frente da soleira (a partir do Nv2) e placa `SIGN:S` ao lado da porta (principalmente Nv1/Nv2). Depende dos pedidos abaixo.
- Compatibilidade com a proposta de interiores: `draft_aplicavel_sobre_interior_full/` e `draft_completa_sobre_interior_full/`.

## 7. Pedidos ao Codeiro (nada de Java foi alterado)

1. **Estandarte automatico fora do eixo da porta.** `ColonyBannerService.spot` usa `(anchorX, maxZ+2)`. Pedido: se o blueprint tiver BANNER, usar essa posicao; senao, colocar o estandarte ao lado, por exemplo `(anchorX+3, maxZ+2)` ou `(anchorX-3, maxZ+2)`, fora do footprint e fora do eixo da porta, respeitando a rotacao do predio.
2. **STAIRS_STONE**: `Rock_Stone_Cobble_Stairs`, com :FACE N/E/S/W (nos rascunhos, `:N`, subindo para o predio). Precisa entrar no enum, na paleta nativa e aceitar :FACE no parser e no `RoofFacingAndToolIdsTest`. Deve contar como caminhavel.
3. **SLAB_STONE**: `Rock_Stone_Cobble_Half` (reservado, nao usado nos rascunhos).
4. **SIGN**: `Furniture_Village_Sign` (placa lateral) ou `Furniture_Tavern_Sign`, com :FACE S na fachada sul.
5. **Porta dupla / porta larga**: `Furniture_Human_Ruins_Door_Large` tem 2 de largura e 4 de altura, alta demais para nossas fachadas. Alternativa: duas DOOR lado a lado. Nos dois casos `BuildingEntrances.localDoor` precisa aceitar vao de 2 como porta. Por isso a porta dupla nao esta nos rascunhos.

## 8. Como aplicar

Depois que a correcao de telhado e empena das Prefeituras terminar:

```bash
cd /workspace/hycolonies-renders/entradas_draft
python3 apply_entrances.py \
  --src /workspace/hycolonies/src/main/resources/Server/HyColonies/Blueprints \
  --out /workspace/hycolonies-renders/entradas_draft/aplicar_agora \
  --mode aplicavel
cp /workspace/hycolonies-renders/entradas_draft/aplicar_agora/*.json \
  /workspace/hycolonies/src/main/resources/Server/HyColonies/Blueprints/
```

O script recusa gravar se `--out` for a mesma pasta de `--src`. Por isso o comando acima gera primeiro numa pasta separada; depois e so copiar os JSON gerados para os oficiais. Ele le cada arquivo de `--src` na hora e so mexe na fachada de entrada e no patio da frente.

Para conferir antes:

```bash
python3 apply_entrances.py --src <oficiais> --out /tmp/entradas_check --mode aplicavel
```

## 9. Testes

- Copia do projeto em `/tmp/hyc-entradas` com a versao aplicavel: `./gradlew test` passou, 178 testes, 0 falhas.
- Telhado: nenhuma celula de telhado mudou. Validador de telhados: 0 erros na versao aplicavel, mesmos 20 avisos que os oficiais ja tinham.
- Footprint, altura maxima, tipo e variante iguais aos oficiais.
- FARMLAND e celulas acima dela: nenhuma mudanca.
- Deteccao de porta: nenhuma porta sul deixou de ser detectada. Em house_cottage Nv3/Nv4, house_manor Nv3/Nv4 e lumber_camp_timberyard Nv3, o ponto detectado anda 1 ou 2 blocos para o sul, para o vao do portico, ainda no mesmo eixo e virado para o sul.
- Moveis alcancaveis: nenhum movel novo ficou sem caminho, tanto sobre os oficiais quanto sobre a proposta de interiores. Na versao completa isso vale considerando a escada como caminhavel.

## 10. Imagens

Em `/workspace/hycolonies-renders/v8_entradas/`:

- `contact_sheet.png`: os 16 predios, antes e depois, Nv1 e Nv4.
- `padrao_entradas.png`: quadro do padrao.
- `prefeitura_antes_depois.png`: as 3 Prefeituras, Nv1 a Nv4.
- `casa_antes_depois.png`: as 3 casas, Nv1 a Nv4.

## 11. Altura livre das entradas (vão do degrau e vão da porta)

Regra do Rômulo, vale para os 16 blueprints e todos os níveis. Nenhuma entrada pode ter só 2 de altura.

### 11.1 Três blocos de ar sobre o caminho

Sobre o topo de cada degrau (STAIRS_STONE, SLAB_STONE), da soleira e do piso de varanda/alpendre/pórtico coberto, no caminho até a porta, ficam pelo menos 3 blocos de ar. Isso inclui beiral e telhado (ROOF_*, palha), não só viga de madeira, e conta o filler das peças shallow/steep.

- Degrau com topo em y=1: y=2, y=3 e y=4 livres; o primeiro bloco acima fica em y=5 ou mais.
- Piso/soleira em y=0: y=1, y=2 e y=3 livres; o primeiro bloco acima fica em y=4 ou mais.

Quando a cobertura do pórtico era baixa, ela subiu (1 ou 2 blocos), os postes laterais foram estendidos e lanternas/cercas em cima dela subiram junto. Lanternas e placas penduradas baixas sobre o caminho subiram ou saíram. O footprint e a praça de spawn não mudaram, e nada passou de maxHeight.

### 11.2 O próprio vão da porta tem 3 de altura

A DOOR ocupa 2 (y=1 e y=2). A célula logo acima dela, na parede (y=3), vira ar, como bandeira de porta. O lintel/viga fica no 4º bloco acima do piso (y=4) ou mais alto.

- Se y=4 já tinha bloco (parede, vidro, piso do andar de cima), ele vira o lintel.
- Se y=4 estava livre, entra um lintel de tronco (STONE_WALL quando os batentes são de pedra).
- Se y=3 era beiral/telhado, a fileira contínua do beiral sobre a fachada sobe 1 e vira o próprio lintel, sem bloco solto em cima do telhado. Quando só parte da fileira podia subir (lanterna ou outro bloco em y=4), subiu o trecho livre em volta do vão.
- Na Prefeitura clássica Nv4, o beiral shallow do pórtico subiu para y=6, porque em y=5 o filler dele batia no telhado plano.

A mesma regra vale para passagens internas sem porta e para vãos de pórtico: a célula y=3 do vão fica livre.

Exceção conferida: em house_l_shape Nv2, as células (2,4), (3,4), (3,6), (3,3) e (3,5) em y=3 são teto interno da ala em L, não passagem. Ficaram como estavam.

Não há blueprint de ferreiro/blacksmith entre os 16.

### 11.3 Como aplicar

```bash
cd /workspace/hycolonies-renders/entradas_draft
python3 apply_entrances.py \
  --src /workspace/hycolonies/src/main/resources/Server/HyColonies/Blueprints \
  --out /tmp/entradas_vao \
  --clearance-only
```

`--clearance-only` copia os blueprints e aplica só estas duas regras (fix_vao.py, fix_door.py e a correção de filler sobreposto). É idempotente. Sem essa opção, o script primeiro redesenha as entradas como antes e depois aplica as regras de altura.

### 11.4 Checker

`/workspace/hycolonies-renders/v14_camas/check_all_016.py` agora reprova (sai com código 1) qualquer entrada com menos de 3 de altura livre, tanto no caminho (degrau, soleira, varanda) quanto no vão da porta, passagem ou pórtico (y=3 ocupado, inclusive por filler sobre a porta).

Backup de antes desta mudança: `/workspace/hycolonies-renders/blueprints_backup_pre_vao_degrau/`.

## 12. Pórtico e escada de pedra removidos (pedido do Rômulo)

O Rômulo reprovou o pórtico de tronco (pilares na frente da fachada, verga e telhadinho), tanto na versão baixa quanto na alta: "simplesmente não deu certo esse approach e estragou seus designs todos". Também pediu para tirar a escada de pedra (STAIRS_STONE, e SLAB_STONE usado como degrau) da frente da porta. A distância entre o telhado e o chão continua sendo 3: com 2 fica apertado.

O que vale agora, nos 16 blueprints e em todos os níveis:

- **Sem pórtico.** Saíram os pilares na frente da fachada, a verga, o telhadinho e as lanternas que ficavam em cima deles. A fachada voltou a ser a original do prédio.
- **Sem escada na frente da porta.** A porta é alcançada direto pelo caminho ou pela soleira, no nível do piso. Onde a soleira ficava 1 acima por causa da fundação, o caminho e a soleira ficam planos até a porta; quando precisa de soleira, ela é um bloco inteiro de pedra (STONE_FLOOR) no nível do piso, nunca escada. Não sobrou nenhum STAIRS_STONE nem SLAB_STONE nos blueprints. As escadas que a fundação em declive cria no código (do Codeiro) não fazem parte dos blueprints e não foram tocadas.
- **Ficam:** caminho, soleira, lanternas no chão ou em poste, placa, estandarte, floreiras, camas e placas de morador das casas.
- **Altura livre de 3 continua.** Sobre a soleira e o caminho, e no vão da porta (DOOR ocupa y=1 e y=2, y=3 fica livre, lintel em y=4 ou mais). Beirais e varandas originais que tinham subido só 1 (de y=3 para y=4) para dar os 3 livres continuam em y=4. Os que tinham subido 2 por causa do degrau desceram para o original +1 (y=4), com as lanternas descendo junto.
- **Prefeitura clássica Nv4:** o beiral shallow sobre a entrada ficou em y=5, e não em y=4, porque em y=4 o filler dele (lado alto) caía sobre o telhado plano em (5..7, 4, 9). Em y=5 sobram 4 livres sobre o caminho. As lanternas das pontas ficam em cima dele, em y=6.
- **Prefeitura courtyard Nv2:** a placa que ficava no beiral lateral foi para (3, 2, 6), na lateral do pátio, fora do caminho.

No script `entradas_draft/apply_entrances.py`, `portico()` e `step()` foram desativadas e não geram mais nada. Rodar o script de novo não recria pórtico nem escada. Atenção: o script ainda redesenha soleira, caminho e decoração, então não deve ser rodado sobre os oficiais sem conferir o resultado.

Backup do estado anterior a esta mudança (com camas e placas de morador): `/workspace/hycolonies-renders/blueprints_backup_pre_sem_portico/`.
Imagens antes/depois: `/workspace/hycolonies-renders/v17_sem_portico/`.
