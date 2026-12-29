# Guia de estilo do HyColonies

Autor: Arteiro · Data: 29/12/2026 (horário de Brasília)
Prévia visual: [`previews/style_sheet.png`](previews/style_sheet.png) (gerada por [`tools/make_style_sheet.py`](tools/make_style_sheet.py))

## 1. Ideia central

O HyColonies deve parecer **parte do Hytale**, não um mod colado por cima. A referência principal de forma é a vila **Kweebec**: madeira escura e quente, musgo e folhas, formas arredondadas e "vivas", luz âmbar de lanterna. A referência de sistema é o MineColonies (prédios por função, níveis, profissões legíveis), mas sem copiar arte.

Três regras que valem para tudo:

1. **Legível de longe.** O jogador vê a colônia da visão aérea (City Cane). Silhueta e cor do telhado precisam dizer "que prédio é" e "que nível é".
2. **Quente e artesanal.** Madeira, pedra, tecido, corda, ferro simples. Nada de neon, metal polido ou plástico.
3. **Limpo.** Contorno escuro consistente, sem serrilhado, sem meio-pixel, sem degradê borrado. Escala sempre inteira.

## 2. O que os prédios atuais mostram

Base: renders gerados em `/workspace/hycolonies-renders/` (outro bot, 29/12/2026):
`prefeitura.png`, `casa.png`, `cabana_do_construtor.png`, `fazenda.png`, `serraria.png`, `armazem.png`, `visao_geral_nivel4.png`.

Diagnóstico (olhando os renders):

- **Todos os prédios têm a mesma cara no nível 4**: caixa quadrada, telhado vermelho em degraus (pirâmide) e, em vários, 4 torres de canto com lanterna. Prefeitura, Casa-Chalé, Cabana, Serraria e Armazém ficam difíceis de distinguir na `visao_geral_nivel4.png`.
- O telhado em pirâmide de degraus parece um zigurate; falta cumeeira, beiral e inclinação de duas águas.
- Paleta única (madeira marrom, pedra cinza, telhado vermelho) em todos os níveis; o nível só aumenta o tamanho.
- Pontos bons: a Fazenda (canteiros, cerca, caminhos) já tem identidade; a fogueira/mesa de entrada dos níveis 1 dá vida.

Direção: cada tipo de prédio ganha **silhueta própria** e um **detalhe de função** (ver seção 8), mantendo a pegada reservada.

## 3. Paleta base (HyColonies)

Cores tiradas como referência dos ícones de móveis Kweebec e de madeira do Hytale (amostragem de cor; nada foi copiado) e ajustadas para ficarem coerentes entre si.

| Papel | Nome | Hex | Uso |
|---|---|---|---|
| Contorno | Tinta | `#2A1A10` | Contorno de ícones, sombras profundas |
| Madeira escura | Casca | `#3B2617` | Vigas, troncos, molduras |
| Madeira média | Tábua | `#6B4527` | Paredes de madeira |
| Madeira clara | Tábua clara | `#9A6A3C` | Destaques, móveis |
| Madeira clara 2 | Carvalho claro | `#C49A5E` | Bordas iluminadas, placas |
| Pedra escura | Pedra sombra | `#5E6166` | Base, fundação |
| Pedra média | Pedra | `#8C8F93` | Paredes de pedra |
| Pedra clara | Pedra luz | `#B9BCBE` | Topo de muros, detalhes |
| Telhado | Telha rubra | `#9C4332` | Telhado padrão |
| Telhado sombra | Telha escura | `#6E2E22` | Face sombreada do telhado |
| Folha escura | Musgo escuro | `#3F4A1E` | Musgo, hera |
| Folha média | Musgo | `#5E6E2A` | Telhado vivo, jardins |
| Folha clara | Broto | `#8A9A3E` | Destaques de folhagem |
| Luz | Âmbar | `#FFB23A` | Lanternas, janelas acesas |
| Luz forte | Chama | `#FF7A1C` | Fogueira |
| Tecido | Linho | `#E6D6B0` | Toldos, faixas, pergaminho |
| Metal | Ferro | `#4B4F57` | Ferragens, ferramentas |
| Destaque UI | Ouro HyColonies | `#F5D07A` | Títulos (já usado nas telas atuais) |

Regras de paleta:

- Cada asset usa **no máximo 4 tons por material** (sombra, base, luz, brilho).
- Luz sempre vem de **cima-esquerda**; sombra vai para baixo-direita.
- O contorno é a cor mais escura do próprio material escurecida, nunca preto puro (exceto detalhes internos pequenos).

## 4. Estilos de cidade

Os estilos acompanham as 4 zonas ligadas às City Canes (`CityCaneTier`: Emerald Wilds, Howling Sands, Whisperfrost Frontiers, Devastated Lands) e a vila Kweebec. Cada estilo troca **materiais e cores**, não a planta: a mesma pegada e a mesma silhueta de função.

### 4.1 Medieval / Madeira (padrão, Emerald Wilds — City Cane T1)

| Elemento | Hex |
|---|---|
| Estrutura (vigas) | `#3B2617` |
| Parede | `#8A5A32` / `#C49A5E` (reboco claro entre vigas) |
| Telhado | `#9C4332` / `#6E2E22` |
| Pedra | `#8C8F93` |
| Detalhe | `#F5D07A` (dourado discreto), `#3E6B4F` (verde-bandeira) |

Forma: enxaimel (vigas aparentes), telhado de duas águas íngreme, chaminé de pedra.

### 4.2 Kweebec / Floresta

| Elemento | Hex |
|---|---|
| Estrutura | `#392715` |
| Parede | `#77603A` / `#8A7243` |
| Telhado vivo | `#4D5921` / `#67762A` / `#8A9A3E` |
| Musgo | `#3F461B` |
| Detalhe | `#FFA01C` (vela/lanterna), `#A1723E` |

Forma: troncos grossos, cantos arredondados, telhado coberto de musgo/folhas, raízes na base, lanternas penduradas.

### 4.3 Deserto (Howling Sands — City Cane T2)

| Elemento | Hex |
|---|---|
| Parede adobe | `#D9B27A` / `#B98A55` |
| Pedra arenito | `#C9A46A` |
| Madeira | `#7A5230` |
| Toldo | `#2F8C8A` / `#E6D6B0` (listras) |
| Detalhe | `#C8553D`, `#3E6FA8` (cerâmica) |

Forma: telhado plano com platibanda, toldos de tecido, pátios, arcos, poucas janelas.

### 4.4 Nórdico / Neve (Whisperfrost Frontiers — City Cane T3)

| Elemento | Hex |
|---|---|
| Estrutura | `#2F2A28` |
| Parede tora | `#5A3E2B` / `#7A573A` |
| Telhado | `#3E4A57` / `#2B333D` |
| Neve | `#E8EEF3` / `#B9C8D6` |
| Pedra | `#6F7780` |
| Detalhe | `#8FD3FE` (gelo), `#C8452D` (vermelho nórdico) |

Forma: toras horizontais, telhado muito íngreme com neve acumulada, telhado de turfa opcional, lareira grande.

### 4.5 Devastado (Devastated Lands — City Cane T4) — opcional

| Elemento | Hex |
|---|---|
| Pedra vulcânica | `#3A3236` / `#55484A` |
| Metal escuro | `#4B4F57` |
| Brasa | `#D9482B` / `#FF7A1C` |
| Detalhe | `#8E2F3C` |

Forma: pedra escura, reforços de ferro, braseiros.

## 5. Proporções e densidade de pixel

- **Blocos/props:** 32 unidades de modelo = 1 bloco; textura com 32 px por bloco. **[ver HYTALE_ASSET_FORMATS.md]**
- **Personagens:** textura com 64 px por bloco.
- **Móveis da colônia** (bancada, placa, baú, fogueira): cabem em 1×1 bloco, no máximo 1×2 (bancada pode ter 2 blocos de largura se o código permitir hitbox maior).
- **Prédios:** altura de parede térrea 3–4 blocos; telhado ocupa 35–50% da altura total; porta com 1 de largura × 2 de altura; janela 1×1.
- **Colono:** manter a escala nativa do Kweebec/humano; acessórios não passam de ~20% da altura do corpo.
- Texturas sempre em múltiplos de 32 px.

## 6. Linguagem de formas

- Formas **grossas e simples**, cantos levemente chanfrados ou arredondados (Kweebec), nada fino demais (mínimo 2 px de espessura em ícone).
- Telhados com **beiral saliente** (1 bloco além da parede quando a pegada permitir) e **cumeeira** marcada.
- Detalhes de função grandes e claros: bigorna/martelo na Cabana, espiga/feno na Fazenda, toras/serra no Lenhador, caixotes/baús no Armazém, estandarte/sino na Prefeitura.
- Assimetria leve (uma chaminé fora do centro, um anexo lateral) para parecer construído à mão.

## 7. Ícones

Tamanhos: **64×64** para itens/blocos, **128×128** para ícones de modelo/NPC (padrão visto nos mods).

Regras obrigatórias (pedido do Rômulo: nítido, contorno limpo, sem serrilhado, cores coerentes):

1. Desenhar no tamanho nativo (64×64) e ampliar só por **escala inteira nearest-neighbor** (×2, ×4, ×8). Nunca redimensionar com filtro suave.
2. **Sem anti-aliasing**: cada pixel é 100% opaco ou 100% transparente (alpha 0 ou 255), exceto sombra projetada, que pode usar alpha em degraus.
3. **Contorno de 1 px** em `#2A1A10` (ou tom escuro do material) em toda a silhueta. Sem pixels de contorno soltos, sem "escada" irregular: diagonais seguem passo constante (1:1, 2:1...).
4. Vista **isométrica** igual à dos ícones do jogo (equivale a `IconProperties.Rotation ≈ [22.5, 45, 22.5]`).
5. Luz de cima-esquerda; 3 tons por material + 1 brilho.
6. Usar só cores das paletas deste guia (base + estilo). Uma família de ícones (ex.: as 4 City Canes) compartilha a mesma base e muda só o detalhe.
7. Margem de 3–4 px até a borda do quadro 64×64.
8. Checagem final: ampliar ×8 nearest e olhar; se aparecer pixel "meio tom" na borda ou serrilhado, refazer.

### 7.1 City Canes T1–T4

Hoje as 4 usam o ícone e o modelo do cajado de madeira vanilla. Proposta: **mesma silhueta de cajado de topógrafo** (haste + anel/mira no topo), evoluindo por tier com a gema da zona:

| Tier | Zona | Gema | Cor da gema | Qualidade no jogo | Evolução visual |
|---|---|---|---|---|---|
| T1 | Emerald Wilds | Esmeralda | `#3FBF6A` / `#1F7A45` | Common | Haste de madeira clara, corda de fibra, gema pequena presa com corda |
| T2 | Howling Sands | Zephyr | `#6FD3E6` / `#2E8FA8` | Uncommon | Haste mais escura, anel de bronze, gema lapidada, faixa de tecido |
| T3 | Whisperfrost | Safira | `#3E6FD8` / `#23408F` | Rare | Haste com detalhes de prata/ferro claro, aro duplo, gema maior, cristais de gelo |
| T4 | Devastated Lands | Rubi | `#D8344A` / `#8E1E30` | Epic | Haste nobre com detalhes dourados `#F5D07A`, coroa no topo, rubi grande, leve brilho |

- A silhueta e o ângulo são idênticos nos 4; o tier se lê pela **gema + acabamento**.
- Modelo: partir da proporção do cajado vanilla para manter `PlayerAnimationsId: "Staff"` e o ponto de pega.
- Arquivos previstos: `Common/Icons/ItemsGenerated/HyColonies_City_Cane_T{1..4}.png` (64×64), `Common/Items/HyColonies/CityCane/CityCane_T{n}.blockymodel` + `CityCane_T{n}_Texture.png`.

## 8. Prédios em 4 níveis

### 8.1 Leitura de nível

| Nível | Leitura | O que muda |
|---|---|---|
| 1 | Acampamento / início | Estrutura pequena, materiais simples (tronco, lona/palha), fogueira ou mesa |
| 2 | Construção básica | Paredes fechadas, telhado de duas águas simples, 1 detalhe de função |
| 3 | Construção consolidada | Pedra na base, telhado com beiral, janelas, anexo lateral, placa |
| 4 | Construção nobre | Material nobre do estilo, detalhes decorativos, estandarte/lanternas, segundo volume (sótão, torre única, chaminé grande) |

O nível deve ser lido por **material + detalhe**, não só por tamanho.

### 8.2 Silhueta por tipo (dentro da pegada reservada)

| Prédio | Pegada / altura | Silhueta proposta | Detalhe de função |
|---|---|---|---|
| Prefeitura | 13×13 / 11 | Corpo largo com **telhado de duas águas alto** e **uma torre central** (sino/estandarte), escadaria frontal | Estandarte da colônia, sino |
| Casa | 9×9 / 9 | Casa de duas águas com chaminé; L-shape mantém o L; Sobrado ganha 2º pavimento com beiral | Floreiras, varal, lenha |
| Cabana do Construtor | 9×9 / 8 | Galpão aberto de um lado, **telhado de uma água (shed)** | Andaime, pilha de tábuas, bancada |
| Fazenda | 11×11 / 7 | Celeiro com **telhado alto e largo** + canteiros | Feno, espantalho, cerca |
| Acampamento de Lenhador | 11×11 / 8 | Abrigo aberto com **pilhas de toras** e cavalete de serra | Toras empilhadas, machado cravado em toco |
| Armazém | 11×11 / 9 | Galpão com **porta larga dupla** e **telhado de duas águas com lanternim** | Caixotes, barris, baús, placa |

### 8.3 Limites técnicos

- Não passar de `footprintWidth × footprintDepth × maxHeight`.
- Os blueprints só têm 14 materiais (`BlueprintMaterial`). Telhado de duas águas dá para fazer com degraus de `ROOF`, mas blocos de escada/laje, vidro, lã colorida ou madeiras diferentes exigem **novos materiais ou novo mapeamento** — isso é ligação com o bot de código.
- Propostas de blueprint devem vir como JSON novos lado a lado (ex.: `docs/art/blueprints_propostas/`), sem sobrescrever os atuais, e com render antes/depois.

## 9. Colonos por profissão

Profissões no código (`WorkerRole`): `FARMER, MINER, LOGGER, SMITH, GUARD, COURIER, MERCHANT, BUILDER`. Hoje todos usam `Appearance: "Kweebec_Rootling"`.

Regra: a profissão se lê por **1 peça de roupa principal + 1 acessório/ferramenta + 1 cor de profissão**.

| Profissão | Peça principal | Acessório / ferramenta | Cor da profissão |
|---|---|---|---|
| Construtor | Colete de couro com bolsos | Capacete simples / cinto de ferramentas, martelo | `#E0A030` (amarelo obra) |
| Fazendeiro | Jardineira / avental | Chapéu de palha, enxada | `#7FAF3A` (verde plantação) |
| Lenhador | Camisa xadrez / colete grosso | Gorro, machado | `#B5432E` (vermelho lenha) |
| Guarda | Túnica com brasão | Elmo leve, lança/escudo | `#3E5F9E` (azul guarda) |
| Entregador | Bolsa a tiracolo | Boné, mochila | `#C98A4B` (couro) |
| Minerador | Avental grosso | Capacete com vela, picareta | `#8C8F93` (pedra) |
| Ferreiro | Avental de couro escuro | Faixa na cabeça, martelo de forja | `#5A4A45` + `#FF7A1C` |
| Mercador | Manto / colete fino | Chapéu com pena, bolsa de moedas | `#8E4A8E` (púrpura) |
| Morador (sem função) | Roupa simples | — | `#E6D6B0` |

Implementação (depende de confirmação):

- **Se o Kweebec aceitar attachments/cosméticos:** criar `Server/Models/HyColonies/HyColonies_Colonist_<Profissao>.json` com `Parent` no modelo do Kweebec + `DefaultAttachments`.
- **Se não aceitar:** usar colonos humanos (rig `Characters/Player.blockymodel` + cosméticos nativos), como fazem mods de NPC de vila; ou diferenciar só pela ferramenta na mão.
- Trocar a aparência por profissão exige código (escolher o role/modelo conforme `ColonistRecord.role`) — ligação com o bot de código.

## 10. Interface

- Manter a estrutura atual das telas, mas aproximar do Hytale: moldura de **madeira escura** (`#3B2617`/`#6B4527`) com 9-slice (`Border`), fundo de **pergaminho/linho** (`#E6D6B0`) ou painel escuro quente (`#2B211A`), títulos em ouro `#F5D07A`.
- Ícones de prédio e profissão de 32×32 ou 48×48 dentro da UI (múltiplos limpos do desenho base).
- Cores de estado: ok `#8FCB6B`, atenção `#F3C969`, erro `#E06A5A`, informação `#8FD3FE`.
- Barras de progresso: manter as atuais (8×8) ou trocar por versões com moldura; sempre escala inteira.

## 11. Checklist de entrega de arte

- [ ] Tamanho certo (64×64 ícone, múltiplo de 32 textura).
- [ ] Ampliado ×8 nearest: sem serrilhado, sem pixel semitransparente na borda.
- [ ] Contorno de 1 px fechado.
- [ ] Cores só das paletas deste guia.
- [ ] Luz de cima-esquerda.
- [ ] Prévia PNG junto da entrega.
- [ ] Caminhos e ids anotados para o bot de código.
