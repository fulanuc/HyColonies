# Estudo de Fachada Dinâmica, Vigas Finas e Foliage — Referência *Medieval Cottage Home*

Autor: Arteiro · Data: 29/12/2026 (America/Sao_Paulo, UTC-3)  
Referência estudada: **Medieval Cottage Home** (autor: *FatalTrouble*, CurseForge #1451285, licença **All Rights Reserved** — uso estritamente de estudo; nenhum arquivo ou asset foi copiado nem entra no projeto).

Pranchas visuais do estudo (leves, ≤ 1600 px, < 400 KB):
- `/workspace/hycolonies-renders/v22_cottage_study/prancha_01_referencia_anotada.jpg` — foto oficial anotada + 4 vistas renderizadas do prefab (frente, lateral, topo, corte) + composição real de blocos.
- `/workspace/hycolonies-renders/v22_cottage_study/prancha_02_cottage_nv4_antes_depois.jpg` — teste da proposta aplicado em cópia da Casa Cottage Nv4 (Antes × Depois, sem alterar blueprints oficiais).

---

## 1. Composição real do prefab estudado

Da análise direta de `FTB_Midieval_Home.prefab.json` (2.917 blocos não-vazios em volume `17 × 20 × 23`, `Y=0..19`), o visual "não-blocado" e cheio de vida vem de **quatro pilares** que funcionam juntos:

1. **Enxaimel nativo com linhas marrons** (`Wood_Village_Wall_Full`, 381 blocos) em vez de bloco branco liso.
2. **Vigas finas e peças sub-bloco (< 1 bloco)** quebrando a caixa em todos os planos (escadas invertidas, meias-lajes, vigas finas, galhos/cachorros, telhado vazado, mureta fina de pedra).
3. **Foliage e desgaste natural** (trepadeiras planas e pendentes + mistura de 4 pedras incluindo 2 musgosas) dando ar vivo e levemente envelhecido/abandonado.
4. **Entorno orgânico** (caminho de terra irregular, tufos de grama, flores, barris/caixotes encostados na base e integração limpa com o terreno).

---

## 2. O segredo das paredes brancas com "linhas marrons"

No HyColonies atual (`NativeBlockPalette.java`), `PLASTER` aponta para `Soil_Clay_Smooth_White` — argila lisa e uniforme, que deixa o 2º andar com aspecto chapado.

No *Medieval Cottage Home*, a parede clara do 2º andar e da empena usa o bloco vanilla do Hytale 0.8.3 **`Wood_Village_Wall_Full`** (da família das 16 cores `Wood_Village_Wall_*_Full` das vilas nativas):
- Ele possui **conexão vertical automática** em 3 estados: `Bottom` (rodapé de madeira, 67×), `Middle` (reboco creme com ripas marrons verticais, 231×) e `Top` (cimalha superior, 67×).
- Combinado com montantes verticais (`Wood_Oak_Trunk` / `Wood_*_Beam`) e travessas horizontais (`Wood_Oak_Trunk` com `rot=4` no eixo Z e `rot=5` no eixo X), cria ritmo vertical e horizontal sem precisar "desenhar" o enxaimel com blocos inteiros grossos.
- **Bônus para variantes futuras de estilo**: o vanilla 0.8.3 já traz `Wood_Village_Wall_White_Full`, `Wood_Village_Wall_Yellow_Full`, `Wood_Village_Wall_Red_Full`, `Wood_Village_Wall_Blue_Full`, `Wood_Village_Wall_Grey_Full`, etc.

---

## 3. Seção Principal 1 — Vigas finas (< 1 bloco) e quebra da silhueta blocada

O que faz o prédio deixar de parecer uma caixa de cubos 1×1×1 é o uso sistemático de **peças menores que um bloco** em transições, bordas e apoios. Todos os IDs abaixo existem no catálogo vanilla 0.8.3 (`src/test/resources/vanilla_block_ids_0.8.3.txt`):

| Elemento | IDs vanilla 0.8.3 | Onde entra no prefab / no prédio | Orientação no Hytale |
|---|---|---|---|
| **Viga fina de madeira** | `Wood_Hardwood_Beam`, `Wood_Softwood_Beam`, `Wood_Darkwood_Beam`, `Wood_Lightwood_Beam` (11 tipos `Wood_*_Beam`) | Montantes intermediários do enxaimel, pilares leves de varanda e travessas horizontais (seção ~⅓ do bloco em vez de tronco 1×1). | `rot=0`: vertical (Y); `rot=4`: horizontal eixo Z; `rot=5`: horizontal eixo X. |
| **Cachorros / mãos-francesas finas** | `Wood_Oak_Branch_Short`, `Wood_Oak_Branch_Long`, `Wood_Oak_Branch_Corner` | Pontas de viga projetadas para fora da empena (no prefab: 8× `Wood_Oak_Branch_Short` em `X=±8`, `Y=8` e `Y=15`, `rot=1` leste / `rot=3` oeste). | `rot=0..3` (N/E/S/W) apontando para fora da parede. |
| **Meia-laje de madeira (cornija/friso)** | `Wood_Hardwood_Planks_Half`, `Wood_Softwood_Planks_Half` | Friso horizontal fino marcando a transição térreo → 2º andar e soleiras/beirais (46× no prefab, quase todas em `rot=8`). | `rot=0..3`: metade inferior; `rot=8..11`: metade superior (cornija/friso). |
| **Escadas de madeira invertidas** | `Wood_Hardwood_Stairs`, `Wood_Lightwood_Stairs`, `Wood_Softwood_Stairs` | **Balanço escalonado** sob o 2º andar (no prefab: 26× `Wood_Lightwood_Stairs` em `Y=5` expandindo a planta de 15 → 17 blocos) e **chanfros/arcos** acima de janelas na empena (`Y=12..16`). | `rot=0..3`: degrau normal (N/E/S/W); `rot=8..11`: **invertida** (mão-francesa/arco); cantos auto-conectam (`Inverted_Corner_Left/Right`). |
| **Beiral vazado com vigas aparentes** | `Wood_Hardwood_Roof_Hollow`, `Wood_Softwood_Roof_Hollow` | Primeira fiada do beiral e underside da empena (102× no prefab), dando profundidade real sob o telhado. | Mesma rotação N/E/S/W de `ROOF`. |
| **Mureta / pilastra fina de pedra** | `Rock_Stone_Cobble_Wall`, `Rock_Stone_Brick_Wall` | **Chaminé esguia** (no prefab sobe até `Y=18` acima da cumeeira sem parecer um bloco 1×1 pesado) e pilares baixos. | Auto-conecta cantos (`Corner`) e faces N/E/S/W. |
| **Tronco deitado (cinturão)** | `Wood_Oak_Trunk` | Cinta horizontal amarrando o 2º andar e a empena (52× horizontais no prefab). | `rot=0`: vertical; `rot=4`: eixo Z; `rot=5`: eixo X. |

**Resumo geométrico para quebrar a caixa**:
- **Balanço do 2º andar** (+1 bloco em relação ao térreo) sustentado por `STAIRS_WOOD_INV` em `Y=3` + `WOOD_HALF:TOP` na fachada.
- **Telhado com beiral saliente** usando `ROOF_HOLLOW` na borda + `WOOD_BRANCH` nas pontas da empena.
- **Chaminé fina** de `Rock_Stone_Cobble_Wall` passando 1–2 blocos da cumeeira.

---

## 4. Seção Principal 2 — Foliage, desgaste e ambiente externo (casa viva e meio envelhecida)

O segundo fator que torna o *Medieval Cottage Home* memorável é que ele **não parece um bloco recém-saído da fábrica**: há vegetação agarrada às paredes e variação de pedra envelhecida, criando um ar orgânico, vivo e levemente abandonado/antigo.

### 4.1 Blocos de desgaste e vegetação verificados no Hytale 0.8.3

| Categoria | IDs vanilla 0.8.3 | Uso no prefab / onde colocar |
|---|---|---|
| **Trepadeira plana na parede** | `Plant_Vine_Wall` (variantes: `Plant_Vine_Wall_Dry`, `Plant_Vine_Wall_Dead`) | 27× no prefab (`Y=1..10`), coladas nas faces da pedra (`Rock_Stone_Brick`), nos cantos, nos pilares da varanda e subindo junto à chaminé. Nunca tapar o centro das janelas. Rotação `0..3` = face N/E/S/W. |
| **Trepadeira / cipó pendente** | `Plant_Vine`, `Plant_Vine_Green_Hanging`, `Plant_Vine_Hanging` | 24× no prefab (`Y=4..11`), penduradas no ar (`AIR` embaixo) sob o balanço do 2º andar e sob o beiral, dando caimento natural. |
| **Pedra envelhecida com musgo** | `Rock_Stone_Brick_Mossy`, `Rock_Stone_Cobble_Mossy`, `Rock_Stone_Mossy` | No prefab, o térreo (`Y=1..5`) mistura **4 pedras**: `Rock_Stone_Brick` (base) + `Rock_Stone_Brick_Mossy` (24×) + `Rock_Stone_Cobble` (19×) + `Rock_Stone_Cobble_Mossy` (18×) — ~35% de pedra musgosa/irregular na base, concentrada perto do chão e dos cantos. |
| **Musgo em parede e telhado** | `Plant_Moss_Wall_Green`, `Plant_Moss_Wall_Green_Dark`, `Plant_Moss_Rug_Green`, `Plant_Moss_Rug_Green_Dark` | Tapete fino de musgo (`Plant_Moss_Rug_Green_Dark`) em 2–4 pontos discretos do telhado/beiral e da soleira de pedra; `Plant_Moss_Wall_Green_Dark` em cantos sombreados da base. |
| **Arbustos, samambaias e grama alta na base** | `Plant_Bush_Green`, `Plant_Bush_Lush`, `Plant_Fern_Forest`, `Plant_Grass_Lush_Tall`, `Plant_Flower_Bushy_Yellow` (já existe como `FLOWER_BED`), `Plant_Flower_Bushy_White` | Encostados na base da casa (dentro do footprint reservado), substituindo sebes retas e simétricas por manchas assimétricas que quebram a linha reta entre parede e grama. |

### 4.2 Regras do ambiente externo
- **Fim da sebe simétrica quadrada**: trocar fileiras contínuas de `LEAVES` na frente por combinação assimétrica de arbusto (`BUSH`), samambaia (`FERN`), grama alta (`GRASS_TALL`), flores (`FLOWER_BED`) e props de trabalho (`BARREL`, `CRATE`).
- **Caminho irregular na entrada**: alternar `PATH` (`Soil_Pathway`) com `STONE_FLOOR` e grama ao redor, em vez de um retângulo rígido.
- **Integração com o terreno**: fundação enterrada (`Y=0` no nível do chão) + vegetação cobrindo os cantos da base — zero paredão exposto.

---

## 5. Mapeamento para o HyColonies e materiais novos a pedir ao Codeiro

### 5.1 Ajuste em material já existente
- **`PLASTER`** (ou novo `VILLAGE_WALL`): hoje mapeado para `Soil_Clay_Smooth_White`. Recomenda-se trocar o primário de `PLASTER` para **`Wood_Village_Wall_Full`** (ou criar `VILLAGE_WALL` separado caso queiramos manter reboco liso em algum prédio). A troca direta em `PLASTER` atualiza automaticamente todos os 16 prédios!

### 5.2 Novos valores sugeridos para `BlueprintMaterial` + `NativeBlockPalette`
Todos os IDs primários abaixo foram conferidos em `src/test/resources/vanilla_block_ids_0.8.3.txt`:

| Novo `BlueprintMaterial` | ID primário Hytale 0.8.3 | Fallbacks | Rotação / sufixo | `BuildStage` / SoftDecor |
|---|---|---|---|---|
| `WOOD_BEAM` | `Wood_Hardwood_Beam` | `Wood_Softwood_Beam`, `Wood_Darkwood_Beam` | `WOOD_BEAM` (Y), `:X`, `:Z` (rots 0, 5, 4) | `FRAME` |
| `WOOD_BRANCH` | `Wood_Oak_Branch_Short` | `Wood_Oak_Branch_Long`, `Wood_Hardwood_Beam` | `:N/E/S/W` (rots 0..3) | `DECORATE` (softDecor) |
| `WOOD_HALF` | `Wood_Hardwood_Planks_Half` | `Wood_Softwood_Planks_Half` | `WOOD_HALF` (base) / `:TOP` (rot 8) | `SOLID` |
| `STAIRS_WOOD_INV` *(ou sufixo `:N_INV` em `STAIRS_WOOD`)* | `Wood_Hardwood_Stairs` | `Wood_Lightwood_Stairs`, `Wood_Softwood_Stairs` | `:N/E/S/W` com rots 8..11 (invertida) | `SOLID` |
| `ROOF_HOLLOW` | `Wood_Hardwood_Roof_Hollow` | `Wood_Softwood_Roof_Hollow`, `Wood_Softwood_Roof` | `:N/E/S/W` (mesmo de `ROOF`) | `DECORATE` |
| `STONE_WALL_THIN` | `Rock_Stone_Cobble_Wall` | `Rock_Stone_Brick_Wall`, `Rock_Stone_Brick` | Auto-conecta (ou `:N/E/S/W`) | `SOLID` |
| `STONE_BRICK_MOSSY` | `Rock_Stone_Brick_Mossy` | `Rock_Stone_Brick` | Nenhuma | `SOLID` |
| `STONE_COBBLE_MOSSY` | `Rock_Stone_Cobble_Mossy` | `Rock_Stone_Cobble` | Nenhuma | `SOLID` |
| `VINE_WALL` | `Plant_Vine_Wall` | `Plant_Vine`, `Plant_Moss_Wall_Green` | `:N/E/S/W` (rots 0..3, face da parede) | `DECORATE` (softDecor) |
| `VINE_HANG` | `Plant_Vine` | `Plant_Vine_Green_Hanging`, `Plant_Vine_Hanging` | `:N/E/S/W` | `DECORATE` (softDecor) |
| `MOSS_RUG` | `Plant_Moss_Rug_Green_Dark` | `Plant_Moss_Rug_Green` | Nenhuma | `DECORATE` (softDecor) |
| `BUSH` | `Plant_Bush_Green` | `Plant_Bush_Lush`, `Plant_Leaves_Oak` | Nenhuma | `DECORATE` (softDecor) |
| `FERN` | `Plant_Fern_Forest` | `Plant_Fern` | Nenhuma | `DECORATE` (softDecor) |
| `GRASS_TALL` | `Plant_Grass_Lush_Tall` | `Plant_Grass_Lush` | Nenhuma | `DECORATE` (softDecor) |

*(Nota: também vale habilitar `:X` e `:Z` em `WOOD_LOG` para troncos horizontais com `rot=5` / `rot=4`, já que hoje `WOOD_LOG` é sempre vertical).*

---

## 6. Proposta: Pacote de Fachada Dinâmica por nível (Nv1–Nv4)

Aplicável a todas as Casas (Cottage, L-Shape, Manor) e demais prédios de enxaimel **sem mudar o footprint reservado** e mantendo 100% das regras do Rômulo:
- **Regras invioláveis**: entrada plana com **≥ 3 blocos livres** (`Y=1..3`), **sem pórtico de tronco** e **sem escada de pedra na frente da porta**, fundação enterrada (`Y=0`), lanternas **na parede** (nunca no telhado) e **zero frestas** entre telhados.

| Nível | Estrutura & Vigas Finas | Parede & Base | Foliage & Entorno |
|---|---|---|---|
| **Nv1** (rústico) | Estrutura simples em `WOOD_LOG` + `WOOD_BEAM` nos vãos; telhado básico. | Base de `STONE_FLOOR` + 20% `STONE_COBBLE_MOSSY`; paredes de madeira/reboco. | 2–3 tufos de `GRASS_TALL` e `FERN` nos cantos, 1 `VINE_WALL` curta. |
| **Nv2** (consolidado) | Entra `WOOD_HALF:TOP` como friso + `ROOF_HOLLOW` na borda do beiral. | `Wood_Village_Wall_Full` no enxaimel; base mistura `STONE_WALL` + 25% musgosa. | `VINE_WALL` em 2 cantos + `BUSH` e `FLOWER_BED` assimétricos na base + 1 barril/caixote. |
| **Nv3** (2 andares + balanço) | **Balanço sustentado por `STAIRS_WOOD_INV`** (`Y=3`), montantes `WOOD_BEAM`, chaminé fina `STONE_WALL_THIN`. | Base 30% musgosa; 2º andar inteiro em `Wood_Village_Wall_Full`. | `VINE_WALL` subindo nos cantos e chaminé + `VINE_HANG` sob o balanço + 2 pontos de `MOSS_RUG` no telhado. |
| **Nv4** (completo, vivo e envelhecido) | Tudo do Nv3 + `WOOD_BRANCH` (cachorros) nas pontas das empenas + viga horizontal `WOOD_BEAM:X` sobre a cornija em `Y=4` (mantendo 3 blocos livres em `Y=1..3`). | 4 pedras misturadas na base (~35% musgosa) + `Wood_Village_Wall_Full` + janelas com moldura fina. | `VINE_WALL` + `VINE_HANG` (fora das janelas!) + 3–4 `MOSS_RUG` sutis no telhado + jardim orgânico assimétrico (arbusto, samambaia, grama alta, flores, barril, caixote) + caminho irregular. |

---

## 7. Resultado do teste na Casa Cottage Nv4

A proposta foi aplicada em cópia de teste (`/workspace/hycolonies-renders/v22_cottage_study/house_cottage_nv4_proposal_test.json`, sem modificar `house_cottage.json`) e comparada lado a lado em `prancha_02_cottage_nv4_antes_depois.jpg`:
- O **footprint 9×9**, as **4 camas no 2º andar**, a **escada interna de madeira**, os **móveis do térreo** e a **placa de moradores** ficaram 100% intactos.
- A entrada continuou plana, sem pórtico e sem escada, com 3 blocos livres (`Y=1..3`) e lanternas na parede.
- Visualmente, a casa deixou de parecer uma caixa branca chapada com sebe quadrada e ganhou ritmo vertical nas paredes, silhueta recortada por peças sub-bloco e acabamento vivo/envelhecido com trepadeiras, pedra musgosa e jardim assimétrico.
