# Changelog

Todas as mudanças relevantes do HyColonies são registradas aqui.
O formato segue o [Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/) e o projeto usa [Versionamento Semântico](https://semver.org/lang/pt-BR/).

A pasta do projeto não é um repositório git. Este histórico foi reconstruído a partir dos commits do GitHub `fulanuc/HyColonies` (branch `main`), das datas de modificação dos arquivos e dos registros de build. As datas são as dos commits no GitHub, convertidas para o horário de Brasília.

## [Não publicado]

Nada por enquanto.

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
