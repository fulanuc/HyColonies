# Roadmap e versionamento do HyColonies

Regra definida pelo Rômulo em 30/12/2026, com base no mapa de 107 funcionalidades do MineColonies (MINECOLONIES_FEATURE_MAP.md). O HyColonies é uma implementação própria, clean-room: o MineColonies indica o que deve existir, não é copiado 1:1.

## Versionamento SemVer

As versões seguem **MAJOR.MINOR.PATCH** ([SemVer](https://semver.org/lang/pt-BR/)).

- Uma **funcionalidade nova** aumenta o **MINOR** e zera o PATCH.
- Uma **correção ou polimento** aumenta o **PATCH**.
- Cada fase do roadmap corresponde a uma minor fixa, de **0.2** a **0.9**. A primeira funcionalidade da fase abre essa minor. Os builds intermediários dentro da mesma fase, incluindo as demais funcionalidades dela, são numerados no PATCH, para preservar a numeração das fases.
- A minor fecha quando todos os itens da fase estiverem atendidos. A primeira funcionalidade da fase seguinte abre a próxima minor.
- Versão atual: **0.1.17-alpha**, compilada e ainda não instalada. A próxima funcionalidade abre a **0.2.0**. O histórico da série 0.1.x não muda.
- Ao fechar cada minor, atualizar este documento, o CHANGELOG.md, o README.md e o status no mapa de funcionalidades. Cada versão publicada recebe uma tag git.

## Critérios para a 1.0

A **1.0.0** só é lançada quando as duas condições forem cumpridas:

1. **Todas as 107 funcionalidades** do MineColonies no mapa estão atendidas: portadas, adaptadas ou deliberadamente substituídas à maneira do HyColonies. Nenhum item pode ficar sem decisão ou apenas marcado para adiar.
2. **Todas as funcionalidades autorais do Rômulo** estão especificadas e implementadas.

## Decisões

- **Portar:** implementar a mecânica com a mesma função, em código próprio.
- **Adaptar:** manter a função, mudando detalhes para o Hytale e para as regras do HyColonies.
- **Substituir:** não implementar a mecânica original e entregar outra solução própria do HyColonies em seu lugar.

As decisões vêm das recomendações do mapa. Os itens que estavam como adiar ou não portar receberam uma decisão definitiva.

## Resumo

| Versão | Fase | Funcionalidades do mapa |
|---|---|---:|
| 0.1.x | Já feitas | 22 |
| 0.2 | Economia Real | 11 |
| 0.3 | Indústria/Ofícios | 15 |
| 0.4 | Defesa | 16 |
| 0.5 | Vida da Vila | 10 |
| 0.6 | Pesquisa | 6 |
| 0.7 | Gestão/UI | 12 |
| 0.8 | Mais prédios/pecuária/estilos | 15 |
| 0.9 | Identidade (raças, mercador, corrupção e outras ideias autorais) | 0 |
| 1.0 | Lançamento 1.0 | 0 |
| **Total** | | **107** |

Decisões: 65 Portar, 38 Adaptar, 4 Substituir.

Verificação: `python3 tools/check_roadmap.py [caminho/para/MINECOLONIES_FEATURE_MAP.md]`.

## Já feitas na 0.1.x

Estes itens já estão implementados, incluindo a Taverna e os Visitantes da 0.1.17-alpha (ainda não instalada).

<!-- roadmap:0.1.x -->
22 funcionalidades.

| # | Funcionalidade | Status atual | Decisão | Como será fechada |
|---|---|---|---|---|
| 1 | Town Hall (Prefeitura) | Tem | Portar | Módulos administrativos da Prefeitura entregues (permissões, mapa, bandeira e registro); faltam pesquisa e missões. |
| 2 | Residence / Home (Casa) | Tem | Adaptar | Já implementado no padrão HyColonies (Nv 1–4), com móveis e camas; falta ligar a filhos/reprodução e felicidade. |
| 3 | Tavern (Taverna) | Feito (0.1.17) | Adaptar | Essencial para recrutamento; usar PlayerSkin.cape nativa do Hytale como pista das skills ocultas. |
| 4 | Builder's Hut (Cabana do Construtor) | Tem | Portar | Já entregue no HyColonies. Ciclo completo de construção, upgrade, reparo e desconstrução; agora também ergue fundação e vilas nativas pelas plantas. |
| 5 | Warehouse (Armazém) | Tem | Portar | Já entregue no HyColonies. Coração logístico integrado ao Request System, agora com tela própria. |
| 6 | Courier's Hut (Cabana do Entregador) | Tem | Portar | Já entregue no HyColonies. Entregador físico e simulado operacionais (PostBox/Stash entram na Fase 3). |
| 60 | Rotina Noturna / Sono | Tem | Adaptar | Sono nas camas entregue na 0.1.4, junto com o encontro na fogueira; falta ligar o sono à felicidade. |
| 63 | Skills RPG & Traits (Atributos) | Tem | Portar | Já implementado; falta conectar cada profissão nova às suas skills primária/secundária. |
| 64 | Inventário Individual do Colono | Tem | Portar | Já entregue no HyColonies. Pronto para uso em coleta física e combate nas Fases 2–4. |
| 65 | Interações & Bolhas de Pedido | Tem | Portar | Já entregue no HyColonies. Comunicação visual direta sobre a cabeça do NPC e em lista. |
| 66 | Visitantes & Recrutamento | Feito (0.1.17) | Adaptar | Portar com o diferencial do HyColonies: skills ocultas sugeridas pela capa nativa. |
| 68 | Pathfinding com Preferência por Ruas | Tem | Portar | Já implementado e testado; ajustar custos conforme novos blocos de estrada surgirem. |
| 69 | Request System Assíncrono & Resolvers | Tem | Portar | Já entregue no HyColonies. Espinha dorsal logística pronta. |
| 70 | Fila de Entregas & Prioridade de Coleta | Tem | Portar | Já entregue no HyColonies. Priorização ativa na fila de entregas. |
| 71 | Estoque Mínimo (Minimum Stock) | Tem | Portar | Já entregue no HyColonies. Reposição automática por prédio funcionando. |
| 74 | Conexão entre Colônias & Caravanas | Tem | Adaptar | HyColonies já vai além do MineColonies aqui; no futuro materializar caravanas físicas nas estradas. |
| 91 | Eventos & Histórico da Colônia | Tem | Portar | Entregue depois da Fase 1; ajuda o jogador a entender o que aconteceu na vila enquanto estava longe. |
| 92 | Build Tool & Preview 3D (Rotação/Espelho) | Tem | Portar | Já implementado e superior em visão aérea; evoluir para seleção direta de estilos e decorações. |
| 93 | Regras de Footprint & Fita de Obra | Tem | Portar | Já implementado; adicionar sinalização visual física (estacas/fita) durante obra ativa. |
| 100 | Permissões & Ranks (Owner, Officer, Friend, Neutral, Hostile) | Tem | Portar | Entregue depois da Fase 1; indispensável para jogar com amigos em servidor multiplayer. |
| 105 | Comandos Admin & Debug (/mc -> /hycolonies) | Tem | Portar | Expandir continuamente com pesquisas e raids nas próximas fases. |
| 106 | Configuração do Servidor | Tem | Portar | Manter toda nova funcionalidade configurável por chave. |

<!-- /roadmap -->

## 0.2 — Economia Real

<!-- roadmap:0.2 -->
11 funcionalidades.

| # | Funcionalidade | Status atual | Decisão | Como será fechada |
|---|---|---|---|---|
| 12 | Farmer's Hut & Farm Fields (Fazenda) | Parcial | Portar | Produção física de trigo e pão entregue na 0.1.3; faltam campos configuráveis, composto e variedade de culturas. |
| 13 | Forester's Hut (Madeireira) | Parcial | Portar | Madeira é o insumo nº 1 de construção; portar derrubada e replantio físico. |
| 14 | Mine (Mina) | Parcial | Portar | Fonte primária de pedra, cobre, ferro e minérios do Hytale para upgrades. |
| 15 | Fisherman's Hut (Cabana do Pescador) | Falta | Portar | Diversifica comida e usa os corpos d'água e fauna aquática do Hytale. |
| 16 | Plantation & Plantation Fields (Plantação) | Falta | Adaptar | Adaptar para plantas especiais, fibras e frutos nativos dos biomas do Hytale. |
| 17 | Composter's Hut (Composteira) | Falta | Portar | Fecha o ciclo agrícola com a Fazenda e Floricultura. |
| 29 | Restaurant / Cook (Restaurante) | Falta | Portar | Vital para dar vida social à vila e alimentar colonos fisicamente. |
| 30 | Bakery (Padaria) | Falta | Portar | Transforma trigo da Fazenda em refeições de tier mais alto para colonos evoluídos. |
| 31 | Kitchen (Cozinha / Chef) | Falta | Adaptar | Integrar às receitas nativas de culinária do Hytale para bônus de felicidade e saturação. |
| 55 | Fome & Saturação | Parcial | Portar | Consumo de comida real entregue na 0.1.3; faltam o Restaurante e a pausa de trabalho quando faminto. |
| 56 | Culinária & Tier de Comida | Falta | Adaptar | Classificar alimentos nativos do Hytale em tiers 1–4 sem precisar duplicar 60 itens. |

<!-- /roadmap -->

## 0.3 — Indústria/Ofícios

<!-- roadmap:0.3 -->
15 funcionalidades.

| # | Funcionalidade | Status atual | Decisão | Como será fechada |
|---|---|---|---|---|
| 32 | Blacksmith's Hut (Ferreiro) | Parcial | Portar | Indispensável para equipar guardas e repor ferramentas dos trabalhadores. |
| 33 | Smeltery (Fundição) | Falta | Portar | Liga a Mina ao Ferreiro; torna a cadeia metálica totalmente autônoma. |
| 34 | Sawmill (Serraria) | Falta | Portar | Desafoga o jogador de craftar dezenas de peças de madeira para o Construtor. |
| 35 | Stonemason's Hut (Pedreiro) | Falta | Portar | Complemento da Serraria para obras Nv 3–4 em pedra. |
| 36 | Stone Smeltery (Forno de Pedra) | Falta | Portar | Automatiza materiais cozidos de construção e combustível (carvão vegetal). |
| 37 | Fletcher's Hut (Flecheiro) | Falta | Portar | Abastece arqueiros e peças têxteis das construções. |
| 38 | Glassblower's Hut (Vidreiro) | Falta | Portar | Janelas e frascos de alquimia sem trabalho manual do jogador. |
| 39 | Dyer's Hut (Tinturaria) | Falta | Portar | Permite estilos arquitetônicos coloridos e bandeiras da colônia. |
| 40 | Mechanic's Hut (Mecânico) | Falta | Adaptar | Adaptar para itens técnicos/engrenagens/armadilhas existentes no Hytale. |
| 41 | Crusher's Hut (Britador) | Falta | Portar | Transforma excesso de pedra da Mina em areia/argila renováveis. |
| 42 | Sifter's Hut (Peneirador) | Falta | Adaptar | Adaptar tabelas de loot e tiers de malha para os materiais do Hytale. |
| 43 | Concrete Mixer's Hut (Betoneira) | Falta | Substituir | O concreto do Minecraft dá lugar a argamassa e reboco produzidos pelo Pedreiro com materiais nativos do Hytale. |
| 44 | Alchemist's Tower (Torre do Alquimista) | Falta | Adaptar | Alquimia é forte no Hytale; abastece curas, druidas e combate. |
| 45 | Enchanter's Tower (Torre do Encantador) | Falta | Adaptar | Adaptar para o sistema de runas/encantamentos/magia do Hytale. |
| 72 | Sistema de Crafting & Ensino de Receitas | Falta | Adaptar | Integrar às bancadas e receitas nativas do Hytale; limite de receitas escalando por nível do prédio. |

<!-- /roadmap -->

## 0.4 — Defesa

<!-- roadmap:0.4 -->
16 funcionalidades.

| # | Funcionalidade | Status atual | Decisão | Como será fechada |
|---|---|---|---|---|
| 11 | Gatehouse (Guarita / Portão) | Falta | Portar | Essencial para cidades muradas e estética medieval/fantástica com guardas no portão. |
| 46 | Guard Tower (Torre de Guarda) | Parcial | Portar | Unidade básica de defesa e visibilidade de segurança nas ruas da vila. |
| 47 | Barracks (Quartel) | Falta | Portar | Permite exército real sem encher a cidade de dezenas de torres isoladas. |
| 48 | Barracks Tower (Torre do Quartel) | Falta | Portar | Parte inseparável do Quartel para defesa de raids avançadas. |
| 49 | Archery (Campo de Arquearia) | Falta | Portar | Casa muito bem com o sistema de 11 skills RPG já existente no HyColonies. |
| 50 | Combat Academy (Academia de Combate) | Falta | Portar | Par do Campo de Arquearia; permite formar guardas de elite sem risco em combate. |
| 81 | Classes de Guarda: Knight, Archer, Druid, Cavalry | Parcial | Adaptar | Começar por Melee e Archer, depois Druid (magia do Hytale) e Cavalry. |
| 82 | Patrulha, Seguir Jogador & Rallying Banner | Falta | Portar | Torna a defesa tática e responsiva; usar nosso RoadRoutePlanner nas rotas de patrulha. |
| 83 | Equipamento Automático de Guardas | Falta | Portar | Fecha o ciclo Ferreiro/Flecheiro -> Armazém -> Guardas. |
| 84 | Raids: Bárbaros (Horda Terrestre) | Parcial | Adaptar | Portar como raids físicos de bandidos/trorks do Hytale marchando até a vila. |
| 85 | Raids: Piratas & Navios Piratas | Falta | Adaptar | Adaptar para colônias costeiras usando navios/acampamentos litorâneos do Hytale. |
| 86 | Raids: Piratas Afogados | Falta | Adaptar | Variante das raids de piratas com criaturas aquáticas mortas-vivas do Hytale, que chegam pela água e atacam a partir da margem. |
| 87 | Raids: Amazonas (Selva) | Falta | Adaptar | Adaptar como facção contextual de selva/bioma do Hytale. |
| 88 | Raids: Nórdicos & Navios Nórdicos | Falta | Adaptar | Encaixa perfeitamente nas zonas geladas do Hytale. |
| 89 | Raids: Egípcios / Deserto | Falta | Adaptar | Encaixa perfeitamente nas zonas desérticas (Scarak/Feran/esqueletos) do Hytale. |
| 90 | Escala de Raids, Alerta & Spawn Seguro | Parcial | Portar | Essencial para raids justas que respeitem muralhas e não destruam vilas iniciantes. |

<!-- /roadmap -->

## 0.5 — Vida da Vila

<!-- roadmap:0.5 -->
10 funcionalidades.

| # | Funcionalidade | Status atual | Decisão | Como será fechada |
|---|---|---|---|---|
| 9 | Graveyard (Cemitério) | Falta | Portar | Dá peso emocional à colônia, recupera equipamento e fecha o ciclo de mortalidade/luto. |
| 51 | Hospital (Hospital) | Falta | Portar | Trabalha junto com o sistema de doenças e ferimentos de combate. |
| 52 | School (Escola) | Falta | Portar | Acelera o atributo Intelligence (já presente no HyColonies) e dá vida ao ciclo de gerações. |
| 53 | Library (Biblioteca) | Falta | Portar | Complementa a Escola para treinar trabalhadores adultos já recrutados. |
| 57 | Felicidade (10 Fatores) | Parcial | Adaptar | Portar os fatores relevantes ao Hytale (moradia, emprego, sono na cama, encontro na fogueira/lazer) e trocar os placeholders de vida e humor por valores reais. |
| 58 | Saúde & Regeneração | Falta | Portar | Necessário para combate real, guardas e Hospital. |
| 59 | Doenças & Curas | Falta | Portar | Cria demanda real pelo Hospital e Alquimista sem punir demais o jogador. |
| 61 | Luto (Mourning) | Falta | Portar | Dá humanidade e consequência real a mortes em raids. |
| 62 | Filhos, Reprodução & Envelhecimento | Falta | Portar | Fecha o ciclo de Casas, Escola e gerações da colônia. |
| 67 | Família & Árvore Genealógica | Falta | Portar | Aba Família simples no inspetor do colono, entregue junto com filhos e reprodução: pais, cônjuge, filhos e irmãos. |

<!-- /roadmap -->

## 0.6 — Pesquisa

<!-- roadmap:0.6 -->
6 funcionalidades.

| # | Funcionalidade | Status atual | Decisão | Como será fechada |
|---|---|---|---|---|
| 54 | University (Universidade) | Falta | Portar | Motor principal de progressão de médio/longo prazo da colônia. |
| 73 | Upgrades de Capacidade do Armazém | Parcial | Portar | Fácil de acoplar ao WarehouseStorageService existente. |
| 76 | Árvore de Pesquisa: Technology (76) | Falta | Adaptar | Curar e adaptar os nós para o ritmo e os materiais do Hytale. |
| 77 | Árvore de Pesquisa: Combat (68) | Falta | Adaptar | Essencial para escalar a defesa da colônia junto com a dificuldade das raids. |
| 78 | Árvore de Pesquisa: Civilian (69) | Falta | Adaptar | Dá progressão orgânica a saúde, educação e qualidade de vida. |
| 79 | Pesquisas Unlockable (4+) | Falta | Adaptar | Ótimo gancho para descobertas de exploração nas zonas do Hytale. |

<!-- /roadmap -->

## 0.7 — Gestão/UI

<!-- roadmap:0.7 -->
12 funcionalidades.

| # | Funcionalidade | Status atual | Decisão | Como será fechada |
|---|---|---|---|---|
| 7 | PostBox (Caixa Postal) | Falta | Portar | Qualidade de vida enorme para retirar materiais da colônia sem vasculhar baús. |
| 8 | Stash (Ponto de Coleta) | Falta | Portar | Par natural do PostBox; simplifica abastecer a colônia após explorar o mundo. |
| 75 | Modos de Contratação (Auto / Manual) | Parcial | Portar | Dá controle fino ao jogador sem obrigar contratação manual de tudo. |
| 94 | Upgrade, Repair & Deconstruction (Work Orders) | Parcial | Portar | Reparo e desconstrução entregues na Fase 1; falta reordenar as ordens de obra. |
| 95 | Scan Tool & Blueprints Customizados | Falta | Portar | Abre o HyColonies para a comunidade criar seus próprios estilos de cidade. |
| 97 | Decoration Controller (Decorações / Ruas) | Falta | Portar | Perfeito para o Construtor erguer ruas (que alimentam o pathing!) e muralhas. |
| 99 | Ferramentas de Gestão (Clipboard, Resource Scroll, Map, Goggles, Scepters) | Parcial | Adaptar | Clipboard, Resource Scroll e mapa da colônia prontos; faltam Goggles e Scepters. |
| 101 | Claim Dinâmico de Território & Proteção | Parcial | Portar | Proteção por área e cargo entregue junto com as permissões; falta o claim dinâmico por chunk e explosões. |
| 102 | Múltiplas Colônias, Abandono & Deleção | Parcial | Portar | Necessário para mundos de longa duração e servidores cooperativos. |
| 103 | Alianças, Feuds & PvP / Guerras de Colônia | Parcial | Substituir | Alianças cooperativas entre colônias de jogadores e vilas NPC, ampliando a diplomacia existente; sem PvP entre colônias, saques ou guerras. |
| 104 | Ranking de Prestígio | Falta | Substituir | Sem placar competitivo entre vilas. O desenvolvimento de cada colônia aparece só no seu próprio histórico e em marcos individuais; Rômulo pediu que o jogo não seja uma corrida competitiva. |
| 107 | Interface Gráfica (BlockUI -> Hytale Custom UI) | Parcial | Adaptar | Construir as telas dos sistemas que ainda faltam (pesquisa, receitas, Taverna, guardas) no mesmo estilo. |

<!-- /roadmap -->

## 0.8 — Mais prédios/pecuária/estilos

<!-- roadmap:0.8 -->
15 funcionalidades.

| # | Funcionalidade | Status atual | Decisão | Como será fechada |
|---|---|---|---|---|
| 10 | Mystical Site (Sítio Místico) | Falta | Adaptar | Encaixa perfeitamente no lore fantástico de Hytale (templo/santuário local). |
| 18 | Simple Quarry (Pedreira Simples) | Falta | Portar | Excelente para obras grandes de pedra sem precisar cavar túneis estreitos. |
| 19 | Medium Quarry (Pedreira Média) | Falta | Substituir | A extração ampliada entra nos níveis superiores da Pedreira Simples, mantendo um único trabalhador por prédio. |
| 20 | Beekeeper's Hut (Apiário) | Falta | Adaptar | Portar usando colmeias/abelhas ou insetos produtores nativos do Hytale. |
| 21 | Flower Shop (Floricultura) | Falta | Portar | Alimenta a Tinturaria e embeleza vilas com a flora variada do Hytale. |
| 22 | Nether Mine (Mina do Nether) | Falta | Adaptar | No Hytale não há Nether: adaptar como Expedição às Zonas Profundas / Cavernas Vulcânicas. |
| 23 | Cowboy's Hut (Vaqueiro) | Falta | Adaptar | Usar bovinos/bisões nativos do Hytale para carne, leite e couro. |
| 24 | Shepherd's Hut (Pastor) | Falta | Adaptar | Usar ovelhas/animais de fibra nativos do Hytale para tecido e comida. |
| 25 | Swineherder's Hut (Criador de Porcos) | Falta | Adaptar | Usar javalis/porcos nativos do Hytale com a mesma base de Herder AI. |
| 26 | Chicken Herder's Hut (Galinheiro) | Falta | Adaptar | Penas alimentam o Fletcher (flechas) e ovos alimentam a Padaria. |
| 27 | Rabbit Hutch (Coelheira) | Falta | Adaptar | Coelheira usa a mesma base de criação dos demais animais e produz pele, carne e ingredientes para poções com animais nativos do Hytale. |
| 28 | Stable (Estábulo) | Falta | Adaptar | Adaptar para as montarias nativas do Hytale e futuras patrulhas montadas. |
| 80 | Sistema de Missões (Quests) & Quest Log | Falta | Portar | Cria histórias emergentes com os moradores e incentiva o jogador a interagir com a vila. |
| 96 | Style Packs (Pacotes Arquitetônicos) | Parcial | Adaptar | Pack medieval entregue; criar outros packs completos com blocos nativos do Hytale (ex.: Kweebec/Woodland, Stonehold, Desert). |
| 98 | Supply Camp & Supply Ship | Falta | Adaptar | Opcional como forma imersiva de começar uma nova colônia ao lado da revitalização de ruínas. |

<!-- /roadmap -->

## 0.9 — Identidade (raças, mercador, corrupção e outras ideias autorais)

<!-- roadmap:0.9 -->
| # | Funcionalidade | Status atual | Decisão | Como será fechada |
|---|---|---|---|---|

Nenhuma das 107 funcionalidades do MineColonies fica pendente para esta fase. Esta minor entrega as funcionalidades autorais listadas abaixo.

<!-- /roadmap -->

### Funcionalidades autorais da 0.9

Fonte principal: [design/racas-mercador-corrupcao.md](design/racas-mercador-corrupcao.md). Estes itens não entram na contagem das 107 funcionalidades.

| Funcionalidade autoral | O que está definido | Situação |
|---|---|---|
| Cidadãos de outras raças | A cidade cresce com raças nativas do Hytale (Kweebec, Feran e outras), além de humanos. | precisa especificação: lista de raças, como chegam, moradia, profissões e aparência |
| Mercador viajante | Aparece a partir de certo tamanho de cidade; chega por estradas rumo à mata; quanto mais longe o fim da estrada, maior a chance; surge além da distância de renderização e chega no fim do dia. | precisa especificação: tamanho mínimo, probabilidades, frequência, mercadorias e percurso |
| Placas no fim das estradas | Estaca de madeira decorativa com placas apontando direções, no fim de cada estrada. | precisa especificação: modelo, posicionamento e quem constrói |
| Kweebecs cativos | Após um avanço oculto, o mercador às vezes traz um Kweebec. Comprar mantém a paz; libertar cria rixa com aquele mercador. | precisa especificação: avanço oculto, preço, destino do cativo comprado e efeitos da rixa |
| Chegada dos Feran | Chegam com o mercador ou por outra mecânica; o jogador pode ignorar, libertar ou agregar à cidade. | precisa especificação: mecânica alternativa, forma de libertar e consequências |
| Corrupção roxa e criaturas noturnas | Manter cativos presos aumenta a corrupção roxa da cidade e faz aparecer criaturas à noite. Haverá várias outras situações de escolha que geram corrupção. | precisa especificação: níveis, outras situações, redução da corrupção, criaturas e balanceamento |
| Skills ocultas dos visitantes | O mapa de funcionalidades sugere usar a capa nativa do Hytale para indicar as skills ocultas dos visitantes da Taverna. | precisa especificação: quais skills são ocultas e como a capa as revela |

Os outros arquivos de `docs/design/` descrevem sistemas já construídos: [fazenda-producao-fisica.md](design/fazenda-producao-fisica.md) (produção física da Fazenda), [moradia.md](design/moradia.md) (moradia e sono) e [visao-aerea.md](design/visao-aerea.md) (posicionamento pela visão aérea). Eles pertencem à base 0.1.x. Novos documentos de design autoral entram na 0.9 e também precisam estar especificados e implementados antes da 1.0.

A decisão do Rômulo de não haver ranking competitivo entre vilas é atendida na 0.7 pela substituição do Ranking de Prestígio.

## 1.0 — Lançamento 1.0

<!-- roadmap:1.0 -->
| # | Funcionalidade | Status atual | Decisão | Como será fechada |
|---|---|---|---|---|

Nenhuma funcionalidade nova fica reservada para a 1.0. Esta versão confere os dois critérios de lançamento, valida a migração dos saves e publica o conjunto completo como versão estável.

<!-- /roadmap -->
