# Fazenda: produção física de comida (0.1.3-alpha)

## Decisão

O Fazendeiro segue o mesmo padrão do Construtor e do Entregador: um motor puro no núcleo
(`FarmerEngine`) e uma ponte com o mundo (`HytaleFarmerBridge`) que lê e coloca blocos reais,
faz o NPC andar com `NativeColonistWalker` e toca a animação de golpe.

Os canteiros são as células `FARMLAND` (`g`, bloco `Soil_Dirt_Tilled`) que já existem nas plantas
da Fazenda. Nenhuma planta precisou ser editada.

O crescimento é controlado pelo mod, não pelo crescimento nativo do cultivo. O crescimento nativo
do Hytale depende de água, fertilizante e luz, e o mod não tem um relógio confiável sobre ele.
O ciclo lógico é: vazio -> plantado (`Plant_Crop_Wheat_Block`) -> crescendo -> maduro -> colheita -> replantio.
A ponte espelha o estágio nos estados visuais do bloco de trigo (`Stage1`, `Stage2`, `Stage3`, `StageFinal`).
Base: 240 s de jogo do plantio à colheita.

Cada colheita coloca no inventário do Fazendeiro itens reais:
- trigo `Plant_Crop_Wheat_Item`: 1 + nível da Fazenda + Stamina/10
- pão `Food_Bread`: max(1, (nível+1)/2 + Stamina/20)

A velocidade de crescimento multiplica por (1 + 0,25 x (nível-1)) x (1 + Stamina/50).
Mais canteiros nos níveis maiores aumentam a produção.

Com 6 ou mais itens, ou sem canteiro para cuidar, o Fazendeiro vai até a entrada do Armazém e deposita
pelo mesmo acessor de baús dos entregadores (baús reais quando o mundo está carregado).
O pão depositado atende os pedidos de comida (`FOOD`, `Food_Bread`) pelo RequestManager e pelos entregadores.

## Fallback diário

Se nenhum NPC de Fazendeiro esteve carregado perto de um jogador naquele dia, o tick diário credita
metade da produção física esperada, em itens reais, direto no Armazém. Colônias sem Fazenda pronta
continuam com a produção abstrata antiga de comida.

## Fome

Um colono com fome e sem comida própria come 1 `Food_Bread` do Armazém; se não houver, 1 trigo.
A retirada do registro é aplicada aos baús reais na próxima visita, antes da sincronização dos baús
(`pendingFoodWithdrawals`). Se o Armazém não tiver comida, vale o estoque abstrato de FOOD, como nos saves antigos.

## Convenção de canteiro para o Arteiro

- Canteiro = caractere da paleta mapeado para `FARMLAND` (hoje `g`), na camada do solo.
- O cultivo fica um bloco acima dessa célula; essa posição deve ficar livre (ar ou planta decorativa baixa).
- Vale rotação e espelhamento da planta, porque os canteiros são lidos da planta transformada.
- Não é preciso marcador novo. Se um dia quiser um marcador próprio, combinar antes; hoje só `FARMLAND` conta.
- Fardos de feno (`HAY_BALE`) dos interiores não são canteiros nem comida; ficam como referência de descanso para depois.
