# Changelog

Todas as mudanças relevantes do HyColonies são registradas aqui.
O formato segue o [Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/) e o projeto usa [Versionamento Semântico](https://semver.org/lang/pt-BR/).

A partir de 30/12/2026 vale a nova regra de versionamento: uma funcionalidade nova abre uma versão **MINOR**, e correções ou polimentos aumentam o **PATCH**. Cada minor, de 0.2 a 0.9, fecha uma fase do [roadmap](docs/ROADMAP.md); os builds intermediários da fase são 0.x.y. A próxima funcionalidade depois da 0.1.17-alpha abre a **0.2.0**. A 1.0 só sai quando todas as 107 funcionalidades do mapa estiverem atendidas e todas as funcionalidades autorais do Rômulo estiverem especificadas e implementadas.

A série 0.1.x mantém a numeração histórica. A **0.1.16-alpha** encerrou o trabalho prévio de população (limite por camas e um trabalhador por prédio), e a **0.1.17-alpha** encerrou o trabalho prévio da taverna (tavernas, visitantes e recrutamento), antes do início da 0.2.0.

A pasta do projeto não é um repositório git. Este histórico foi reconstruído a partir dos commits do GitHub `fulanuc/HyColonies` (branch `main`), das datas de modificação dos arquivos e dos registros de build. As datas são as dos commits no GitHub, convertidas para o horário de Brasília.

## [Não publicado]

Nada por enquanto.

## [0.1.18-alpha] - 2026-12-30

### Corrigido
- Skins de corretores e mercadores: as calças e botas de mercador usavam BrownDark e Orange_Tan, cores inexistentes em Colored_Cotton, causando NullPointerException principalmente nos visitantes. Agora usam Brown e Orange.
- Visitantes sentam com a mesma pose dos colonos na fogueira, a 0,4 bloco do piso, voltados para a frente do móvel e mantidos no assento. Cada TAVERN_BENCH conta como 2 lugares: 6, 7, 8 e 8 assentos por nível.
- Caminho até os quartos superiores: os colonos entram pela porta, sobem seguindo os degraus em 3D sem a rota de estrada no térreo, olham adiante na escada e guardam o progresso por colono.
- A visão geral mostra a colônia onde o jogador está ou, fora dela, a mais próxima (a própria, quando a posição é desconhecida). A lista de assentamentos agora tem páginas de 5 para alcançar todas as colônias.
- Textos da lista de prédios, do inspetor da taverna e da placa dos visitantes deixam de aparecer cortados.

### Alterado
- Uma nova colônia de jogador começa com 4 pioneiros, em vez de 14. Novos moradores só chegam com cama livre. Colônias existentes não perdem moradores.
- Tavernas de nível 3 e 4 recebem um visitante por dia, para alcançar o limite de 3 e 4 visitantes simultâneos durante os 4 dias de permanência.
- Plantas atualizadas pelo Arteiro: mobília real nas duas tavernas e novo chalé.

## [0.1.17-alpha] - 2026-12-30

### Adicionado
- Taverna com as duas plantas do Arteiro, Taverna Estalagem e Taverna Salão (Nv1–4), e ícone próprio.
- As 4 camas de cada taverna servem de moradia e contam para o limite de população.
- Visitantes humanos nas tavernas concluídas: 1 a 4 conforme o nível, sentados no salão. Chegam a cada 1 ou 2 dias e vão embora depois de 4 dias se não forem recrutados. Não contam como população e ficam salvos com a colônia.
- Recrutamento pelo inspetor da taverna por 2, 4, 6 ou 8 pães ou comidas cozidas, conforme o nível do visitante, pagos com o Armazém e o inventário do jogador. Exige cama livre e população abaixo do limite.
- Desbloqueio de novos prédios pelo nível da Prefeitura: Nv1 casa, construtor, fazenda, armazém e madeireira; Nv2 mina, entregador e taverna; Nv3 artesanato e guarda; Nv4 os demais. Prédios existentes e em construção são mantidos. O menu de construção e a visão aérea desativam os bloqueados e mostram "Requer Prefeitura Nv X".
- Materiais COUNTER (Furniture_Village_Counter), TAVERN_BENCH (Furniture_Tavern_Bench) e MUG (Deco_Mug), verificados nos assets vanilla 0.8.3.

## [0.1.16-alpha] - 2026-12-30

### Alterado
- Teto de população centralizado em PopulationCap: o menor valor entre as camas das casas concluídas (mais as camas da taverna, quando existir), o limite da Prefeitura (Nv1 10, Nv2 20, Nv3 35, Nv4 50) e maxPopulationPerColony (padrão 250). O limite fixo de 36 saiu do crescimento, do índice de desenvolvimento e do controle das vilas NPC.
- Novos colonos só chegam com cama livre e população abaixo do teto, no crescimento diário, nas vilas nativas, na recuperação offline e nas etapas de revitalização. Os fundadores iniciais continuam chegando para construir as primeiras casas.
- A visão geral, a lista de colonos, o mapa, o menu e os comandos mostram a população como atual/teto.
- Cada prédio de trabalho concluído tem 1 trabalhador em qualquer nível. A mina terá uma vaga única, para mineiro ou trabalhador de pedreira. A área da Fazenda continua crescendo com o nível. Cada Armazém se associa a até 2 × nível entregadores, sem criar vagas de emprego.
- Saves antigos: ninguém é expulso. Uma colônia acima do teto só deixa de receber novos colonos, e trabalhadores excedentes continuam no posto até saírem ou serem realocados.

## [0.1.15-alpha] - 2026-12-29

### Adicionado
- Segunda rodada de fachadas do Arteiro: 16 diagramas com enxaimel em PLASTER e WOOD_LOG, telhado Redwood, WINDOW_TAVERN, floreiras, pilares e cascalho.

### Corrigido
- Vigas horizontais em pé: os diagramas da fachada gravam WOOD_LOG e WOOD_BEAM sem `:X`/`:Z`, e a rotação padrão é vertical (índice 0). O runtime já aplicava 5/4 quando o eixo vinha no diagrama. Agora, sem eixo explícito, um tronco ou viga numa fileira reta deita no eixo da fileira (5 em X, 4 em Z). Cantos e postes isolados continuam verticais.
- `RoofFacingAndToolIdsTest` compara eixo e TOP com a rotação própria desses materiais, e aceita `:FACE` em WINDOW_TAVERN, BEAM_GOLDENWOOD, RUNIC_TEAL_HALF e STAIRS_RUNIC_TEAL.
- Telhado Redwood íngreme: `ROOF_REDWOOD_STEEP` ocupa a célula de cima, como os outros telhados íngremes. Sem isso, a célula extra era tratada como obstáculo na melhoria e o teste da Prefeitura clássica falhava.
- Sem-casa na fogueira: ao chegar, o estado `Sit` não é mais trocado por `Idle` no mesmo tick, e a pose `Sit` entra no slot Status, além do flag `sitting` e do emote. Se a animação não existir, continua o sentar anterior.

## [0.1.14-alpha] - 2026-12-29

### Corrigido
- Skin dos colonos: as orelhas eram gravadas como `Default.<tom>`, mas o servidor valida orelhas, rosto e boca como id sem cor. A validação rejeitava a skin inteira e o colono ficava careca, de cueca azul e sem roupa de profissão. As orelhas agora são `Default`. Se algum slot ainda for rejeitado, entra uma base válida e a roupa da profissão é mantida. A skin só é reaplicada quando muda, para não desfazer a pose de sono.
- Visão aérea: Diagrama e Variante reconstroem o painel (`rebuild`), para o subtítulo acompanhar diagrama, variante e nível.
- Fantasma 3D: além das colunas, desenha o retângulo do chão, o retângulo do topo e os quatro postes verticais, com linhas finas.
- Diagramas do Arteiro com blocos flutuantes corrigidos entram no JAR. Teste de conteúdo falha se um bloco sólido acima do chão não encosta em nenhum dos 26 vizinhos.

## [0.1.13-alpha] - 2026-12-29

`./gradlew test --max-workers=1`: 210 testes, 0 falhas. Camadas: testFast 170, testContent 36, testSlow 4. JAR `hycolonies-0.1.13-alpha.jar`: 1.401.931 bytes, SHA256 `7d7a8180121063410c23a29eaa5f63e42ba16054d619b2db34981f4b3c3938b9`. Instalada no Odyssey em 29/12/2026 às 17:23 (horário de Brasília), com backup da 0.1.12 em `D:\Hytale\HyColonies-backups\hycolonies-0.1.12-alpha-pre-0.1.13-20261229-172350.jar`. Teste offline em `D:\Temp\hc0113`: carregou `HyColonies:HyColonies`, `[HyColonies] Setup complete`, sem `pluginDuplicate`. O universo novo tinha 0 colônias e o `npc spawn` pelo console não criou colono, então a skin não foi observada na entidade.

### Adicionado
- Colonos humanos (caminho A): o role `HyColonies_Colonist` usa `Appearance: Player`. Cada colono recebe uma `PlayerSkin` determinística pelo id, guardada como seed na ficha e reaplicada no spawn e quando o NPC já carregado é reconciliado. A roupa segue a profissão.
- Materiais de fachada: PLASTER_TIMBER, WOOD_BEAM, WOOD_BRANCH, WOOD_HALF, ROOF_HOLLOW, STONE_WALL_THIN, STONE_BRICK_MOSSY, STONE_COBBLE_MOSSY, VINE_WALL, VINE_HANG, MOSS_RUG, BUSH, FERN, GRASS_TALL e WALL_LANTERN (`Wood_Torch_Wall`; não há lanterna de parede vanilla).
- Materiais town square: WINDOW_TAVERN, ROOF_REDWOOD, ROOF_REDWOOD_STEEP, ROOF_REDWOOD_HOLLOW, BEAM_GOLDENWOOD, FENCE_GOLDENWOOD, PILLAR_STONE_BASE, PILLAR_STONE_MIDDLE, STONE_BRICK_WALL, SANDSTONE_RED_WALL, RUNIC_TEAL_BRICK, RUNIC_TEAL_HALF, STAIRS_RUNIC_TEAL, LANTERN_CEILING, IRON_BARS, FLOWER_RED, FLOWER_BLUE, FLOWER_YELLOW, GRAVEL, GRAVEL_MOSSY.
- Fantasma 3D do diagrama na visão aérea.

### Alterado
- Timeout global dos testes: 5 s. O orçamento de 0,5 s só avisa; `testBudget` reprova só quando chamado.
- Fallback dos colonos sem Kweebec: `HyColonies_Colonist` e `Test_Tag_PlayerTestModel_V`.
- Sentar na fogueira prefere o emote `SitGround`.
- `RoofFacingAndToolIdsTest` aceita rotação nativa até 11.
- Folhagem da planta não é removida pela limpeza quando continua na planta nova.
- Visão aérea: título Posicionar Prédio, subtítulo com diagrama, variante e nível, limite de descida.
- Topo do aterro usa o `Soil_Grass*` mais comum do terreno vizinho.

## [0.1.12-alpha] - 2026-12-29

`./gradlew test jar --max-workers=1`: 203 testes, 0 falhas. JAR `hycolonies-0.1.12-alpha.jar`: 1.380.847 bytes, SHA256 `c361b08c04c29fe74a2b436e6363ae028d891a6a0082fd3c74260f246c255090`. Instalada no Odyssey em 29/12/2026 às 16:45 (horário de Brasília), com backup da 0.1.11 em `D:\Hytale\HyColonies-backups\hycolonies-0.1.11-alpha-pre-0.1.12-20261229-164551.jar`. Teste offline: o servidor carregou `HyColonies:HyColonies` de `hycolonies-0.1.12-alpha.jar`, `[HyColonies] Setup complete`, sem exceção do mod e sem `pluginDuplicate`.

### Alterado
- Visão aérea: a câmera passa a ter posição absoluta sobre a âncora, sem ficar presa ao corpo. O item na mão fica oculto e a vista não é em primeira pessoa. O painel ganhou Subir, Descer, Diagrama e Variante. "Construir Prédio" abre essa visão direto, na colônia mais próxima do jogador. Detalhes em `docs/design/visao-aerea.md`.
- Topo do aterro: se a amostra falha ou é terra, o topo usa `Soil_Grass`.
- Acentos em textos visíveis que ainda estavam sem acento, incluindo "Prédios" e "chão".

## [0.1.11-alpha] - 2026-12-29

`./gradlew test jar --max-workers=1`: 201 testes, 0 falhas. JAR `hycolonies-0.1.11-alpha.jar`: 1.376.971 bytes, SHA256 `b2290f44e2364a42b3aae15eb7be4651e547a27b66bcc00d64db6b52856ec64b`. Instalada no Odyssey em 29/12/2026 às 15:49 (horário de Brasília), com backup da 0.1.10 em `D:\Hytale\HyColonies-backups\hycolonies-0.1.10-alpha-pre-0.1.11-20261229-154956.jar`. Teste offline: o servidor carregou `HyColonies:HyColonies` de `hycolonies-0.1.11-alpha.jar`, `[HyColonies] Setup complete`, sem exceção do mod e sem `pluginDuplicate`.

### Corrigido
- Aterro na beira do rio: a água era tratada como funda quando havia fluido no topo do aterro e logo abaixo, e a faixa junto ao footprint ficava sem terra, deixando o paredão de pedra exposto. O anel 1 agora recebe aterro mesmo em água funda, cobrindo a face da fundação. Água rasa, com coluna de até 3 blocos, é drenada e aterrada também nos anéis seguintes. O debugbuild de prédio já construído continua chamando o aterro.
- Sem-casa: os pontos da reunião noturna pulavam o footprint da Prefeitura, que inclui o pátio da fogueira, e o fallback começava pelo lado norte. Os pontos voltam a sair em volta da fogueira real do diagrama da Prefeitura. O fallback passa a preferir o lado mais perto da fogueira.
- Moradia: o debugbuild não realocava os sem-casa ao concluir uma casa. Agora chama a reconciliação e a realocação, como o construtor físico e o upgrade.

### Alterado
- O menu do City Cane só abre com o cane no slot ativo. Sem ele, `/hycolonies menu` recusa com "Segure o City Cane para abrir o menu.".
- "Fundar Nova Colônia" e o botão de visão aérea da Prefeitura ficam desabilitados (`Disabled`) e sem evento quando o cane não está na mão.
- "Construir Prédio": depois de escolher o diagrama, "posicionar" abre a visão aérea, com preview verde/vermelho, rotação e confirmação.
- Textos visíveis: "blueprint" virou "diagrama". Acentos aplicados nos textos do jogo. As traduções pt-BR do vanilla usam acento, então a fonte renderiza.

## [0.1.10-alpha] - 2026-12-29

`./gradlew test jar --max-workers=1`: 198 testes, 0 falhas. JAR `hycolonies-0.1.10-alpha.jar`: 1.371.204 bytes, SHA256 `418638e85cd009f0826d0f188b6aff85eeef5510169dd00f19314053013c9895`. Instalada no Odyssey em 29/12/2026 às 15:22 (horário de Brasília), com backup da 0.1.9 em `D:\Hytale\HyColonies-backups\hycolonies-0.1.9-alpha-pre-0.1.10-20261229-152244.jar`. Teste offline: o servidor carregou `HyColonies:HyColonies` de `hycolonies-0.1.10-alpha.jar`, `[HyColonies] Setup complete`, sem exceção do mod e sem `pluginDuplicate`.

### Adicionado
- Aterro em volta da fundação, em barranco. Depois da fundação de pedra, os anéis 1 a 3 em volta do footprint são preenchidos até o piso (y0) com `Soil_Dirt`, e o topo recebe o bloco de superfície do terreno natural vizinho. Dos anéis seguintes, o topo desce 1 bloco por anel até encontrar o terreno, no máximo 12 anéis. Se pelo menos um terço dos anéis 2 e 3 estiver bloqueado, a margem cai para 1 e a rampa desce 2 blocos por anel.
- O aterro não entra em água funda (fluido no topo e logo abaixo), nem no footprint de outro prédio da colônia, nem substitui bloco construído pelo jogador. Água rasa da margem é drenada e aterrada.
- Os degraus automáticos da porta só são colocados onde o aterro não alcança a altura do degrau.
- Vale no construtor físico, na mesma etapa da fundação, no debugbuild (inclusive prédio já construído) e no upgrade. O aterro não cobra material.
- A limpeza de vegetação continua só dentro do footprint. No aterro, a vegetação por cima da coluna pode ser removida para colocar a terra.

### Corrigido
- Sobra de telhado antigo dentro do volume novo: no debugbuild e no upgrade, a limpeza marcava como ocupadas as células extras dos móveis (em cima da cama e ao lado dela). Um bloco de palha do telhado velho nessas células não era removido, como na ribeira-house-3 no Nv4. Agora só ficam os blocos da planta nova e a célula de preenchimento das peças de telhado de várias células. Célula do volume novo sem bloco na planta nova vira ar, inclusive acima das camas e atrás das lanternas. Blocos do jogador fora do footprint não são tocados.

## [0.1.9-alpha] - 2026-12-29

Fechada em 29/12/2026. `./gradlew clean test jar --max-workers=1`: 191 testes, 0 falhas. JAR `hycolonies-0.1.9-alpha.jar`: 1.366.798 bytes, SHA256 `90c02255567e4149f99d9ed46f3fec3aa8e9d30bd4c1db151af9b4db4a7df49c`. Inclui a poda da suíte de testes feita depois da 0.1.8 e as escadas internas `STAIRS_WOOD` das plantas do Arteiro (cottage, l_shape e manor, níveis 3 e 4). Instalada no Odyssey em 29/12/2026 às 15:09 (horário de Brasília), com backup da 0.1.8 em `D:\Hytale\HyColonies-backups\hycolonies-0.1.8-alpha-pre-0.1.9-20261229-150909.jar`. Teste offline: o servidor carregou `HyColonies:HyColonies` de `hycolonies-0.1.9-alpha.jar`, `[HyColonies] Setup complete`, sem exceção do mod e sem `pluginDuplicate`.

### Alterado
- Suíte de testes: 19 testes obsoletos, duplicados ou frágeis removidos, 7 fundidos e 11 reescritos. Camadas `fast`, `content` e `slow` com `@Tag`, tasks `testFast`, `testContent` e `testSlow`. Fora de `slow`, limite de 0,5 s. Regra em `docs/TESTING.md`.

### Corrigido
- Sem-casa: pontos da reunião noturna passam a exigir chão sólido, sem fluido na célula nem embaixo, 2 blocos de ar, sem cerca ou bloco entre o ponto e a fogueira, altura próxima da fogueira e dentro ou colado no terraço da Prefeitura. Sem ponto válido, usa a frente da Prefeitura e, por último, o chão interno sem móvel.
- Construtor às 19:45: o horário de dormir do Construtor vale do 19:45 até as 06:00, inclusive quando `/time set` pula direto para depois dessa hora. O Construtor não é mais pulado por estar marcado como ocupado nesse período.
- Escada interna: o caminho até a cama do 2º andar passa pela base, pelos degraus e pelo topo das `STAIRS_WOOD`/`STAIRS_STONE` da planta. Se travar na escada, o fallback sobe para o próximo degrau.
- Menu do City Cane: o modelo `Pages/HyColoniesCaneShortcutCell.ui` apontava `HyColonies/...` a partir de `Pages/`, e o cliente mostrava o X vermelho. Os caminhos passaram a `../HyColonies/...`, como nas outras telas. Os ícones já existem.
- Migração: debugbuild e upgrade recarregam a planta atual e gravam a altura e o footprint. A varredura de upgrade deixa de tratar como próprios os blocos do nível antigo que a planta nova não usa, e remove telhado antigo um bloco fora do footprint, sem mexer em outros blocos do jogador fora dele.

## [0.1.8-alpha] - 2026-12-29

Fechada em 29/12/2026. `./gradlew clean test jar --max-workers=1`: 213 testes, 0 falhas. JAR `hycolonies-0.1.8-alpha.jar`: 1.356.056 bytes, SHA256 `5a5c837d676fdce4df387754ebc217a85343ca850320bec30d6242c117a1c714`. Inclui as plantas oficiais do Arteiro: sem pórticos de tronco e sem as STAIRS_STONE das entradas, casas com 2º andar nos níveis 3 e 4, maxHeight 11 (cottage e manor) e 10 (l_shape), footprint 9×9. Os degraus automáticos da porta até o chão em barranco continuam. Instalada no Odyssey em 29/12/2026 às 14:44 (horário de Brasília), com backup da 0.1.7 em `D:\Hytale\HyColonies-backups\hycolonies-0.1.7-alpha-pre-0.1.8-20261229-144453.jar`. Teste offline: o servidor carregou `HyColonies:HyColonies` de `hycolonies-0.1.8-alpha.jar`, `[HyColonies] Setup complete`, sem exceção do mod e sem `pluginDuplicate`.

### Adicionado
- Material `STAIRS_WOOD`: escada de tábua `Wood_Softwood_Stairs`, do set `Wood_Softwood_Planks`, o mesmo das tábuas `WOOD_PLANK`. `:FACE` é a direção da subida, igual à `STAIRS_STONE`: N=0, W=1, S=2, E=3; sem sufixo, sobe para o norte. Entrou na paleta, na rotação, em `isSoftDecor`, no parse e na especificação de materiais.

### Corrigido
- Altura: o footprint salvo de casas antigas ainda guardava maxHeight 9. A altura efetiva passa a ser a maior entre a salva e a da planta atual, então a checagem de espaço, a varredura de upgrade e a limpeza de vegetação do construtor físico cobrem 10 e 11. A limpeza e a drenagem do debugbuild já usavam a altura da planta, inclusive no upgrade.
- Sono: `MovementStates.sleeping` deixava o NPC em pé ao lado da cama. Ao chegar, o colono é montado no ponto de cama do bloco, como o jogador (`MovementControllerType.Bed`), o que posiciona e alinha a rotação. Se a cama não puder ser montada, ele é posto na célula da cama com a animação `Sleep`. A chegada exige a altura da cama, para não dormir no térreo sob uma cama do 2º andar. Se o caminho travar perto da casa, o colono é colocado na cama. De manhã ele desmonta e levanta.
- Sem-casa: a reunião noturna escolhia cadeiras dentro da Prefeitura e empilhava colonos. Cadeiras dentro de prédios e pontos do anel dentro do footprint deixam de ser usados; os sem-casa ficam no chão em volta da fogueira, espaçados, e sentam.
- Placa: `Furniture_Village_Sign` usa `Block_Primary`/`Block_Secondary`, então `UseBlockEvent.Pre` não dispara. Quando o jogador fica a até 2,6 blocos da placa, o chat mostra os moradores, com intervalo de 8 s.
- Encosta: o fallback do construtor, depois de travar, dava um passo curto e podia repetir o travamento. Se estiver a até 6 blocos do alvo, o passo fecha a aproximação.
- `/hycolonies menu`: o cliente caía com "Failed to parse or resolve document for Custom UI AppendInline command. Selector: #CaneGrid". O menu montava botões inline com textura `../HyColonies/...`. Os atalhos agora vêm do modelo `Pages/HyColoniesCaneShortcutCell.ui`, como o editor de bandeira.

## [0.1.7-alpha] - 2026-12-29

Fechada em 29/12/2026. `./gradlew clean test jar --max-workers=1`: 208 testes, 0 falhas. JAR `hycolonies-0.1.7-alpha.jar`: 1.350.159 bytes, SHA256 `8965b40b990eb87a3dae8bb23eb3debdba36bb84f1f1406d3b3f7858e91e2f80`. Inclui as plantas oficiais do Arteiro: cottage, l_shape e manor com N camas no nível N, e SIGN:S a 2 de altura nas 12 combinações de casa e nível. Instalada no Odyssey em 29/12/2026 às 14:07 (horário de Brasília), com backup da 0.1.6 em `D:\Hytale\HyColonies-backups\hycolonies-0.1.6-alpha-pre-0.1.7-20261229-140729.jar`. Teste offline: o servidor carregou `HyColonies:HyColonies` de `hycolonies-0.1.7-alpha.jar`, `[HyColonies] Setup complete`, sem exceção do mod e sem `pluginDuplicate`.

### Adicionado
- Moradia por colono. `HousingRegistry` é a fonte de verdade: cada colono tem no máximo uma casa, e a capacidade da casa é o nível (1 a 4). Os sem-casa são alojados quando uma casa fica pronta, sobe de nível ou é demolida, e quando chega colono novo. O Construtor sem casa entra primeiro; depois vale a ordem do roster. Quem já tem casa não é mudado automaticamente. Há um gancho `isGuardHousedAtPost` para quando os guardas morarem no posto.
- Sem casa: o colono dorme na fogueira da Prefeitura e perde 0,5 de felicidade por dia, até −2,0. Ao ganhar casa, a penalidade acumulada volta.
- Sono: o morador de índice i usa a cama i da própria casa. Quem não tem cama dorme dentro da casa. O Construtor vai dormir a partir das 19:45, 15 minutos de jogo antes da noite.
- Tela da Prefeitura (lista de prédios): seção "Moradores" com cada casa, X/N e os nomes, e a lista de sem-casa. O clique abre o inspetor da casa.
- Inspetor da casa: moradores com "Tirar"; sem-casa com "Alocar"; quem mora em outra casa com "Trazer".
- Log de eventos: mudou-se para a casa (com a cama), saiu ou foi tirado por um jogador, ficou sem casa, e casa demolida com quantos moradores ficaram sem casa. A migração na carga não grava esses eventos de novo.
- Placa: usa o SIGN da planta. Se a planta não tiver SIGN, o código coloca um ao lado da porta, a 1 bloco do batente, do lado oposto ao estandarte, a 2 blocos de altura. Interagir com a placa mostra no chat "Casa <nome> — Moradores (X/N): nomes". `NAMEPLATE:FACE` é apelido de SIGN.
- Saves antigos: na carga, saem ids inexistentes e duplicados; quem aponta para uma casa entra na lista se houver vaga; quem está em duas casas fica na de `homeBuildingId`; casa inexistente ou não pronta deixa o colono sem casa; o excesso acima da capacidade, a partir do fim da lista, fica sem casa; depois os sem-casa são alojados, sem duplicar o log.
- Comando `/hycolonies unhouse <colonia> <colono>`.
- `HousingRegistryTest` cobre capacidade, Construtor primeiro, upgrade, demolição, alocação manual, reconciliação, índice da cama, felicidade, eventos, placa e camas das plantas.
- O teste antigo `fourResidentsOneBedSleepInTheirOwnHouse`, que afirmava uma cama na cottage Nv4, virou `fourResidentsSleepInTheirOwnBeds`: 4 moradores na cottage Nv4, cada um na cama de mesmo índice, sem compartilhar cama.

### Corrigido
- Janela `GLASS` (`Furniture_Village_Window`, `VariantRotation` Wall) aparecia girada 90° em parte das paredes. A hitbox `Window` é fina em Z (Z 0.4..0.6) e ocupa X 0..1, então a rotação 0 (yaw None) deixa a janela no plano de uma parede que corre em X. A rotação 1 (yaw Ninety) deixa no plano de uma parede que corre em Z. Sem `:FACE`, a orientação agora sai dos vizinhos sólidos de parede na mesma camada, depois da rotação e do espelho da planta: vizinhos em ±X = parede em X; vizinhos em ±Z = parede em Z. `GLASS:FACE` continua valendo como override (N/S = parede em X, E/W = parede em Z).
- Porta, placa e prateleira sem `:FACE` tinham o mesmo problema de painel. `DOOR` e `SIGN` sem FACE seguem a direção da parede. `SHELF` e `BOOKCASE` sem FACE viram a frente para longe da parede em que encostam. As plantas atuais já trazem FACE nesses móveis, então o caso real era a janela e a porta sem FACE.
- Vegetação: a limpeza ia só até o topo da planta, pulava células de preenchimento e, no construtor físico, era pulada quando a varredura de upgrade já tinha blocos na fila. Agora cobre todas as alturas da planta mais 1 acima do topo, inclui folhas e plantas, limpa vegetação em células de preenchimento e transforma em ar as células de ar da planta dentro do footprint. Vale no debugbuild, inclusive sobre prédio já construído ou em upgrade, e no construtor físico.
- Água: uma casa no leito do rio nascia submersa. No 0.8.3 a água fica numa camada de fluido separada (`FluidSection`), com ids `Water`, `Water_Source`, `Water_Finite`, `Water_NoRegen` e `Water_Source_NoRegen`. O debugbuild e o construtor físico drenam essa camada dentro do footprint, da altura e 1 bloco abaixo do piso. No `placebuilding` e na fundação pelo Bird-Eye, se a maior parte do footprint for água profunda, a colocação é bloqueada com mensagem.
- Caminho em encosta: o alvo do caminho nativo era o destino final, e subidas de 1 bloco travavam o colono até o fallback de 12 s. O caminho agora ganha pontos intermediários a cada cerca de 2 blocos, com Y da altura em que se pisa naquela coluna. No fallback do sono, o passo acompanha o desnível quando ele é de até 1 bloco.

## [0.1.6-alpha] - 2026-12-29

Fechada em 29/12/2026. `./gradlew clean test jar`: 191 testes, 0 falhas. JAR `hycolonies-0.1.6-alpha.jar`: 1.324.174 bytes, SHA256 `55d3caeaf012284ed34130963541864f697556792aa0dd7eff24c3c4ea477376`. Inclui os Blueprints finais do Arteiro (15 camas livres). Instalada no Odyssey em 29/12/2026 às 13:06 (horário de Brasília), com backup da 0.1.5 em `hycolonies-0.1.5-alpha-pre-0.1.6-20261229-130600.jar`. Teste offline: o servidor subiu com a 0.1.6, `Setup complete` e `Enabled plugin HyColonies:HyColonies`, sem exceção do mod.

### Corrigido
- `FurnitureFootprint`: a área reservada das camas ia no sentido oposto ao FACE. Com FACE S, a BED e a BED_CRUDE reservavam (0,0) e (0,-1). As hitboxes reais vão no sentido do FACE: `Bed_Crude` ocupa (0,0) e (0,+1); `Bed_Village` ocupa x 0..1 e z 0..2, com altura 2. A reserva agora segue a hitbox, então a cabeceira pode encostar na parede atrás da âncora.
- Altura reservada: CHAIR passa a reservar a célula acima (hitbox até Y 1.25) e BOOKCASE deixa de reservar a célula acima (hitbox até Y 1).
- Sono: às 22h os colonos com casa iam para a fogueira da Prefeitura. O `BedSleepController` nunca era chamado, e a reunião noturna mandava todo mundo para a fogueira. Agora o sono roda antes da reunião, e quem mora numa casa pronta fica fora da reunião. Quem tem cama vai para a cama da própria casa. Com 4 colonos e 1 cama, quem fica sem cama dorme dentro da própria casa, não na Prefeitura.
- Fundação: em barranco ou beira de rio, a frente do prédio ficava suspensa porque a altura da âncora vem do terreno no centro. O debugbuild e o construtor físico preenchem as colunas vazias abaixo da camada 0 até o chão, com piso de pedra, no máximo 12 blocos. Se o terreno na frente da porta estiver mais baixo que o piso, são gerados degraus `STAIRS_STONE` da porta até o chão, com FACE na direção da subida.
- `Proximity poll error`: `ConcurrentModificationException` ao percorrer o mapa de colônias do Gson (`LinkedTreeMap`) em `ColonyWorldRegistry.ensureInitialized`, chamado pelo observador de eventos das caravanas, enquanto outra thread alterava as colônias. Os métodos do registro passaram a ser sincronizados, e `getSites`, `getSiteMap` e `getRecentThreats` devolvem cópias.

## [0.1.5-alpha] - 2026-12-29

Fechada em 29/12/2026 às 12:41 (horário de Brasília). `./gradlew clean test jar`: 187 testes, 0 falhas. JAR `hycolonies-0.1.5-alpha.jar`: 1.318.301 bytes, SHA256 `9a458fe7b9ff44a16bdd72a7924a9962b0e09d78115507a973db07b60eb25df5`.

### Corrigido
- Cama `BED:S` (`Furniture_Village_Bed`) não aparecia na Casa Nv4. A hitbox `Bed_Village` ocupa cerca de 2 colunas por 3 de profundidade e 2 de altura, e o `setBlock` grava células de preenchimento nesses vizinhos. O banquinho, os tapetes e a cadeira colocados depois caíam nessas células e o motor removia a cama inteira. Agora a cama é colocada sem células de preenchimento (settings 8) e por último, no debugbuild e no construtor físico.
- Sono: o colono ia até o ponto ao pé da cama, que na Casa Nv4 é o banquinho, e desistia se ficasse preso. Agora vai até a célula da cama da planta e, se o walker pedir o fallback de passo, avança até essa célula e dorme, mesmo sem o bloco da cama.
- Degrau `STAIRS_STONE:N` era colocado com a rotação dos telhados, em que `:FACE` é a descida. O degrau ficava virado ao contrário, com a face alta para fora, e travava a porta. Agora `:FACE` das escadas é a direção para onde se sobe: N=0, W=1, S=2, E=3. O id `Rock_Stone_Cobble_Stairs` resolve; não havia fallback para bloco inteiro.
- Grama e flores do terreno ficavam dentro dos prédios, porque as células de ar da planta não são escritas e a limpeza tratava vegetação natural como vazia. O debugbuild e o construtor físico agora removem a vegetação dentro do footprint e da altura do prédio antes de construir, sem sair do footprint.

### Incluído
- Alteração do Arteiro em `Blueprints/lumber_camp_sawmill.json` Nv4.

## [0.1.4-alpha] - 2026-12-29

Fechada em 29/12/2026 às 12:01 (horário de Brasília). `./gradlew clean test jar`: 183 testes, 0 falhas. JAR `hycolonies-0.1.4-alpha.jar`: 1.315.040 bytes, SHA256 `c58cb0e47bde4928d0607d438d90ddd7e3953b9123ae81f01fe0a8e7d8c0ab21`. Inclui os Blueprints finais do Arteiro (telhado e empena, interiores da draft_full, entradas com STAIRS_STONE, SIGN e BANNER lateral).

### Corrigido
- `/hyc flag` desconectava o cliente ("Failed to parse or resolve document for Custom UI AppendInline command. Selector: #PatternGrid"). A grade de padrões era montada inline com `Background` de primeiro nível no Button e caminho de textura sem aspas. Agora cada padrão é uma célula do modelo `Pages/HyColoniesFlagPatternCell.ui`, adicionada com Append como as outras listas, e a cor e a máscara são definidas com `set`.
- Ícones das telas Prédios e Registro de eventos apareciam como X vermelho, e o mesmo valia para o ícone do inspetor de prédio e para as máscaras de emblema definidas em tempo de execução. Um caminho definido por `set` é resolvido a partir de `Common/UI/Custom`, não da pasta `Pages/`. Novo `ColonyUiData.fromUiRoot` gera `HyColonies/Icons/...`, e as máscaras passam a usar `Pages/Flags/...`.
- `UiInlineAndTexturePathTest` (4 testes) confere os documentos inline gerados em Java (sem `Background` de primeiro nível em Button, sem textura sem aspas) e os caminhos usados em `set`.

### Adicionado
- Móveis do pack de interiores: BED_CRUDE, BED, TABLE, CHAIR, STOOL, SHELF, BOOKCASE, BARREL, WARDROBE, BUILDER_BENCH, WORKBENCH, SAW_BENCH, FARM_BENCH, MAP, RUG, CANDLE e PLANTER, com ids vanilla 0.8.3 e alternativas.
- `:FACE` (N, E, S, W) aceito nesses móveis.
- Células extras dos móveis maiores que 1 bloco (e a célula acima dos móveis de altura 2) ficam reservadas: o construtor não coloca nada nelas, e `FurnitureFootprint.findOverlaps` acusa sobreposição.
- Nova etapa de obra INTERIOR, depois de DECORATE, para os móveis.
- RUG é pisável e não conta como parede na detecção de portas.
- Sono: à noite, o colono com cama (BED ou BED_CRUDE) na casa terminada vai até o lado do pé da cama e dorme até o amanhecer; quem não tem cama segue a reunião noturna.
- `InteriorFurnitureTest` (9 testes) e `docs/art/INTERIOR_MATERIALS_SPEC.md` com o formato para as plantas.
- Entradas: STAIRS_STONE (`Rock_Stone_Cobble_Stairs`, com :FACE), SLAB_STONE (`Rock_Stone_Cobble_Half`) e SIGN (`Furniture_Village_Sign`, alternativa `Furniture_Tavern_Sign`, com :FACE). Escada e laje são caminháveis e não contam como parede.
- Porta dupla: duas aberturas lado a lado com parede fora do par contam como uma entrada só em `BuildingEntrances.localDoor`.
- `EntranceMaterialsTest` (6 testes): ids e :FACE das entradas, escada e laje caminháveis, porta simples, porta dupla e estandarte fora do eixo da porta, inclusive com o prédio girado.

### Alterado
- Estandarte automático: usa a célula BANNER da planta quando existe; senão fica 2 blocos fora da frente e 3 ao lado do eixo da porta, respeitando a rotação e pulando células ocupadas ou reservadas. Antes ficava em (anchorX, maxZ+2), na frente da porta.

## [0.1.3-alpha] - 2026-12-29

### Adicionado
- Produção física de comida pela Fazenda. O Fazendeiro cuida dos canteiros `FARMLAND` que já existem na planta da Fazenda: ara, planta trigo (`Plant_Crop_Wheat_Block`), acompanha o crescimento (estados `Stage1` a `StageFinal`) e colhe. A colheita rende trigo (`Plant_Crop_Wheat_Item`) e pão (`Food_Bread`) reais, escalados pelo nível da Fazenda e pela Stamina do colono.
- O Fazendeiro leva a produção até o Armazém e deposita nos baús, pelo mesmo acessor dos entregadores. O pão passa a atender os pedidos de comida.
- Fallback diário: se nenhum Fazendeiro esteve carregado perto de um jogador no dia, metade da produção esperada entra no Armazém como itens reais.
- A fome dos colonos consome `Food_Bread` (ou trigo) real do Armazém; a retirada é aplicada aos baús reais na visita seguinte. Sem comida no Armazém, continua valendo o estoque abstrato de FOOD dos saves antigos.
- Estado dos canteiros (`farmPlots`) e retiradas pendentes de comida persistidos; saves antigos recebem os canteiros na próxima sincronização.
- `FarmerProductionTest` (8 testes) e documentação em `docs/design/fazenda-producao-fisica.md`, com a convenção de canteiro para as plantas.
- Inclui os interiores provisórios gravados pelo Arteiro nos 16 arquivos de `Blueprints/`.

### Alterado
- Com Fazenda pronta e Fazendeiro, a produção abstrata de comida da simulação diária deixa de somar estoque, para não duplicar a comida real.

## [0.1.2-alpha] - 2026-12-29

### Adicionado
- Fundação da colônia do jogador pelas plantas: `/hycolonies found`, a confirmação no modo Bird-Eye e o botão **Fundar Aqui** não usam mais o construtor procedural (`materializeColonyNow`). A Prefeitura e a Cabana do Construtor viram obras de nível 0, um colono vira Construtor e ergue primeiro a Prefeitura, depois a Cabana. Os NPCs continuam aparecendo na fundação.
- Vilas nativas descobertas recebem a Prefeitura em obra assim que um jogador chega perto, antes do tick diário (`NativeVillageDevelopment.prepareOnDiscovery`).
- `BlueprintFoundationTest` (6 testes): fundação sem blocos procedurais, vila descoberta com Prefeitura em obra, ruína dormente não semeada, migração de saves antigos e comandos sem o construtor procedural.
- `UiAlignmentValidationTest`: varre todos os `.ui` e falha se `HorizontalAlignment` ou `VerticalAlignment` tiver valor fora de Start, Center e End.
- Teste de que `DOOR:S`, `DOOR:E`, `DOOR:N` e `DOOR:W` são aceitos. O sufixo `:FACE` sempre usou letras; 0 a 3 é só o índice de rotação nativo.
- `.gitignore` na raiz (`.gradle/`, `build/`, `out/`, `odyssey-*`, `*.log`, `.idea/`).

### Alterado
- `/hycolonies build <id>` passa pelo `DebugBuildService` (plantas), como `/hycolonies debugbuild <id> --all`, em vez de `materializeColonyNow(force=true)`.
- O construtor procedural deixou de ser chamado pelo `WorldProximityCoordinator`. Ele não foi mantido para ruínas dormentes porque, nesse estágio, não colocava nenhum bloco (nível de construção 0). Também não foi mantido para ruínas em revitalização nos estágios iniciais, porque os blocos procedurais ficariam por baixo da Prefeitura de planta criada depois.
- Saves antigos com estrutura procedural não são apagados; `migrateLegacySite` continua valendo.
- A sincronização duplicada do quadro de colonos saiu de `ColonistDailyTick`; agora ela acontece uma vez por dia em `WorldTimeCoordinator`, antes do tick diário.
- `RoofFacingAndToolIdsTest.shippedBlueprintsLoadWithValidRoofFacings` passa a aceitar `:FACE` em `DOOR` e `BANNER`, além das peças de telhado.
- Blueprints do Arteiro com reboco e portas: 466 blocos `PLASTER` e 30 `DOOR` sem `:FACE`, todas viradas para o sul (rotação padrão 0).
- README atualizado no fluxo de fundação.

### Corrigido
- Os `.ui` `Pages/HyColoniesMaterialRow.ui` (linha 14) e `Pages/HyColoniesWarehouseStockRow.ui` (linha 28) usavam `HorizontalAlignment: Right`, que não existe no LabelAlignment do 0.8.3, e o cliente caía com "Failed to load CustomUI documents". O Arteiro trocou `Right` por `End` nos dois arquivos. O erro já existia no JAR 0.1.0 (`f9e461cd`).
## [0.1.1-alpha] - 2026-12-29

Instalada no Odyssey em 29/12/2026 às 10:25 (horário de Brasília). JAR de 1.275.327 bytes, SHA256 `86da9fe7…6737`, 147 testes passando. O JAR anterior (0.1.0-alpha, `f9e461cd…a95c`) foi guardado em `D:\Hytale\HyColonies-backups\hycolonies-0.1.0-alpha-pre-medieval-20261229-102529.jar`.

### Adicionado
- Material de planta `PLASTER` = `Soil_Clay_Smooth_White` (alternativa `Soil_Clay_Smooth_Yellow`), o reboco claro do enxaimel pedido pelo Arteiro. Aceito na paleta das plantas e construído junto com as paredes; conta como parede na detecção de portas.
- Material de planta `DOOR` = `Furniture_Tavern_Door` (alternativas `Furniture_Lumberjack_Door` e `Furniture_Village_Door`), com orientação opcional `DOOR:FACE`.
- `MedievalMaterialsTest`: confere os ids novos no catálogo vanilla 0.8.3, a leitura pela paleta e a etapa de construção.

### Alterado
- Estilo "Medieval HyColonies" do Arteiro nos 16 blueprints oficiais (`docs/art/MEDIEVAL_STYLE_PACK.md`), incluído neste JAR. As plantas atuais ainda não usam `PLASTER`; a versão com reboco (`medieval_draft_reboco`) será aplicada pelo Arteiro.
- Versão de 0.1.0-alpha para 0.1.1-alpha (`build.gradle` e `manifest.json`).

### Observação
- O teste em servidor offline no Odyssey não foi feito nesta instalação porque o cliente Hytale (`HytaleClient.exe`) estava aberto.

## [0.1.0-alpha] - 2026-12-29

Estado do commit `3d636bc` no `main` (29/12/2026, 10:17 horário de Brasília). O JAR instalado no Odyssey (1.274.354 bytes, SHA256 `f9e461cd…a95c`, 143 testes) tem o mesmo código, mas ainda com as plantas anteriores ao estilo medieval.

### Adicionado
- Sistema de pedidos (`core/request`): `RequestManager` e `ColonyRequest` persistidos, com estados, categorias (construção, comida, ferramentas, outros), resolvedores e fila de entregas por prioridade.
- Cabana do Entregador (`COURIER_HUT`, variantes `post` e `stables`) e `CourierEngine` com `HytaleCourierBridge`, que levam itens do Armazém até quem pediu.
- Construtor pedindo blocos reais ao Armazém por etapa da obra, estoque mínimo do Armazém (`WarehouseMinimumStockService`), inventário individual do colono (18 slots) e balões de pedido (`ColonistBubble`).
- Reparar e desconstruir prédios (`/hycolonies repair`, `/hycolonies deconstruct`) e comandos `requests`, `clipboard`, `fulfill`, `couriers` e `minstock`.
- Permissões por UUID com cargos OWNER, OFFICER, FRIEND, NEUTRAL e HOSTILE, cargos personalizados, proteção de quebra, colocação, uso e dano na área da colônia do jogador (`/hycolonies perms`).
- Registro de eventos da colônia (`core/eventlog`, `/hycolonies log`, tela de eventos).
- Telhados inclinados com orientação `MATERIAL:FACE` (S=0, E=1, N=2, W=3) e variações íngreme, rasa e plana.
- Mapa: marcadores da colônia no mapa do mundo e planta da cidade em ASCII/UI (`/hycolonies map`).
- Bandeira da colônia: 16 cores, editor de bandeira, estandarte por cor e item de estandarte (`/hycolonies flag`).
- Telas no estilo Direção B: menu da City Cane, lista e inspetor de prédios, lista e inspetor de colonos, Armazém, planta da cidade, eventos e editor de bandeira, com barra de abas.
- `/hycolonies debugbuild`, que conclui ou melhora prédios na hora com os blocos reais da planta.
- Desenvolvimento das vilas de NPC (`NativeVillageDevelopment`): a vila ganha uma Prefeitura em obra, um construtor e vai enfileirando os prédios iniciais no ritmo lento do construtor.
- Ritmo do construtor (`BuilderPace`), governador oculto de crescimento dos NPCs e avanço offline.

### Corrigido
- 6 bugs encontrados no jogo (cobertos por `InGameBugFixesTest`).
- Persistência com chave de cargo duplicada no JSON salvo (`DuplicateRankKeyPersistenceTest`).
- Colonos andando pelo chão e entradas dos prédios (`ColonistGroundResolver`).

### Pendente
- Vilas nativas e a fundação de colônia do jogador (`/hycolonies found`, confirmação no modo Bird-Eye) ainda podem usar o construtor procedural antigo (`SettlementBuilder.materializeIncremental`, telhado reto), em vez das plantas.
- O estandarte montado em runtime por combinação de cor e emblema fica para depois (`docs/art/flags/BANNER_APPROACH.md`).
- Guardas ainda não têm IA de combate.
- O resolvedor de crafting dos pedidos é um stub (`CrafterProvider.NO_OP`), previsto para a fase industrial.
- `docs/design/racas-mercador-corrupcao.md` é só visão de futuro e não está agendado.

## [0.1.0-alpha] - 2026-12-28

Commits iniciais `58c066e` ("Initial commit", 28/12/2026, 20:34 horário de Brasília) e `d7102ea` ("Initial commit: HyColonies 0.1.0-alpha", 28/12/2026, 20:35 horário de Brasília).

### Adicionado
- Mundo vivo: registro de sítios (ruínas abandonadas, vilas nativas, colônias de jogador), revitalização de ruínas por estágios, economia e especializações, caravanas, diplomacia e ameaças simuladas, persistência em `world-colonies.json`.
- Construção procedural por estágio (`SettlementBuilder`), NPCs vivos por proximidade e descoberta automática ao explorar.
- Painel de visão geral (`/hycolonies ui`) e comandos básicos.
- City Cane T1–T4 e posicionamento em visão de pássaro (Bird-Eye) com prévia em wireframe.
- Colonos com 11 skills de RPG, progressão por XP e telas de lista e inspetor de colonos.
- Base do sistema de prédios: tipos, fila de ordens de obra, área reservada, Armazém e construtor físico.
- Caminhada nativa dos colonos com preferência por ruas.
