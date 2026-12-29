# Pesquisa de UI — HyColonies (Hytale 0.8.3)

Autor: Arteiro · Data: 29/12/2026 (horário de Brasília)
Direção base: [`STYLE_GUIDE.md`](../STYLE_GUIDE.md)

---

## 1. Telas vanilla do Hytale 0.8.3

### 1.1 O que foi inspecionado no box

Em `/workspace/hytale-assets/vanilla/Common/UI/Custom/Common.ui` (1.044 linhas) está o arquivo-mestre de estilos e templates de UI do Hytale. Ele define o sistema atual de UI customizada (`.ui`, DSL declarativa com chaves, importada pelos mods via `$C = "../Common.ui";`).

Padrões nativos confirmados no `Common.ui`:

- **Janela padrão (`@DecoratedContainer`):**
  - Cabeçalho (`Group #Title`) com textura horizontal 9-slice `Common/ContainerHeader.png` (`HorizontalBorder: 50, VerticalBorder: 0`) e ornamento superior centralizado `Common/ContainerDecorationTop.png` (`236×11`, `Top: -12`).
  - Corpo (`Group #Content`) com textura 9-slice `Common/ContainerPatch.png` (`Border: 23`), padding interno `17px` (`Full: 9 + 8`).
  - Ornamento inferior `Common/ContainerDecorationBottom.png` (`236×11`, `Bottom: -6`).
  - Botão de fechar no canto superior direito `Button #CloseButton` (`32×32`, `Top: -8, Right: -8`, `Common/ContainerCloseButton.png` + estado `Hovered`).
- **Botões nativos:**
  - `@TextButton` (primário): estados `Default`, `Hovered`, `Pressed`, `Disabled` com `PatchStyle` 9-slice (`Common/Buttons/Primary.png`) e sons nativos (`@ButtonSounds`).
  - `@SecondaryTextButton` (secundário): tom ardósia neutro.
  - `@CancelTextButton` (destrutivo/cancelar): `Common/Buttons/Destructive.png` com `@ButtonsCancel`.
  - `@SmallDefaultTextButtonStyle`: variante compacta (`Common/ButtonSmall.png`, `Border: 6`) para botões dentro de linhas de lista.
- **Paleta nativa do Hytale:**
  - Fundo escuro azul-ardósia profundo (`#141c26`, `#0a0f17`, `#1b2432`).
  - Texto principal claro (`#eef2f7`, `#ffffff`), texto secundário azul-acinzentado (`#c8d6e4`, `#96a9be`, `#737d85`).
  - Títulos e destaques em ouro quente (`#f5d07a`, `#ffcc4a`).
- **Controles extras no `Common.ui`:** `@TabNavigation`, `@DefaultScrollbarStyle`, `@CheckBoxWithLabel`, `@DropdownBox`, `@TextField`, `@Title`.

### 1.2 O que falta extrair do `Assets.zip` do Odyssey

No momento, `/workspace/hytale-assets/vanilla/Common/UI/` contém **apenas `Common.ui`**. Para conferência visual exata das texturas originais (só estudo, sem copiar), faltam extrair do `Assets.zip`:

1. `Common/UI/Custom/Common/ContainerPatch.png` (moldura 9-slice principal)
2. `Common/UI/Custom/Common/ContainerHeader.png`, `ContainerDecorationTop.png`, `ContainerDecorationBottom.png`
3. `Common/UI/Custom/Common/ContainerCloseButton.png` e `ContainerCloseButtonHovered.png`
4. `Common/UI/Custom/Common/Buttons/*.png` (Primary, Secondary, Destructive, Disabled e variantes Hovered/Pressed)
5. `Common/UI/Custom/Common/ButtonSmall*.png`, `DropdownBox*.png`, `Scrollbar*.png`, `TextField*.png`
6. Fontes nativas em `Common/Fonts/` (para confirmar peso e família usada no `Default` e `Title`)

> Como o HyColonies terá suas próprias texturas 9-slice em `Common/UI/Custom/HyColonies/`, isso não bloqueia o design — apenas serve de conferência de proporção no jogo.

---

## 2. Mods populares de Hytale (CurseForge, Modtale e GitHub) + Referências de RPG/Colônia

> **Regra:** estudo estritamente conceitual de layout, hierarquia e usabilidade. Nenhum asset ou código foi copiado.

### 2.1 Mods de Hytale estudados

| Mod | Fonte / Link | Downloads / Popularidade | Padrão de UI observado |
|---|---|---|---|
| **MMO Skill Tree & Abilities** | [CurseForge](https://www.curseforge.com/hytale/mods/mmo-skill-tree) · `.ui` em `hytale-deep-study` | 485k+ downloads (Top 25 CurseForge 2026) | Hub amplo (`1360×880`) sobre `$C.@DecoratedContainer`; abas de navegação; grade de cards de habilidade (`SkillCard.ui`) com barra de progresso, nível e ícone; paleta escura (`#1a2633`, `#c8d6e4`, `#96a9be`) + destaque dourado `#ffcc4a`. |
| **RPG Leveling And Stats/Skills** & **LevelingCore** | [Top 25 CurseForge](https://hytalecharts.com/news/best-hytale-mods-2026-top-mods-curseforge) · [GitHub LevelingCore](https://github.com/AzureDoom/LevelingCore) | 568k+ downloads (RPG Leveling) / #1 favoritos Modtale (LevelingCore) | Popup compacto (`600×630`) com `$C.@DecoratedContainer`; cabeçalho com título dourado `#FFD700`; linhas de atributo com valor alinhado à direita (`#c7d1d8`, `#bfcdd5`, `#737d85`); leaderboard em tabela rolável limpa. |
| **BetterMap** | [Top 25 CurseForge](https://hytalecharts.com/news/best-hytale-mods-2026-top-mods-curseforge) | 1M+ downloads (#1 CurseForge) | Mapa em destaque ocupando 70–75% do popup + coluna lateral de legenda, filtros de marcadores e botões de zoom/foco. |
| **EcoTale Quests** | [CurseForge](https://www.curseforge.com/hytale/mods/ecotale-quests) | 10.1k+ downloads | Abas por frequência/categoria (Diárias, Semanais, Marcos); cards de missão com barra de progresso numérica, ícone de recompensa e badge de conclusão. |
| **KyuubiSoft Quest System** | [CurseForge](https://www.curseforge.com/hytale/mods/kyuubisoft-quest-system-story-daily-weekly-quest) | Destaque RPG/Quests | Padrão clássico de RPG: abas superiores (História / Diárias / Semanais / Loja), lista de seleção à esquerda e detalhe completo à direita com recompensas e botão de ação fixo no rodapé. |
| **Coins & Markets** | [CurseForge](https://www.curseforge.com/hytale/mods/coins-markets) | 7.6k+ downloads | Telas de loja/economia com saldo visível no topo, lista de itens com ícone + nome + estoque + preço e botões rápidos de ação por linha. |
| **rRPGCore** | [CurseForge](https://www.curseforge.com/hytale/mods/rrpgcore) | Framework RPG | Progressão de profissões e moedas (cobre/prata/ouro) com fichas claras de status e barra de maestria por profissão. |
| **Party Info & Pings** e **Waypoints** | Estudados em `hytale-top10-study` (Top 10 Modtale) | Top 10 Modtale | Popups médios (`550×650` e `700×600`) sobre `$C.@DecoratedContainer`; linhas modulares (`*Entry.ui`) de altura fixa (48–62px) com ícone/status à esquerda e botão compacto à direita. |
| **HyUI** e **QuestLines GUI** | [HyUI CurseForge](https://www.curseforge.com/hytale/mods/hyui) · [GitHub](https://github.com/Elliesaur/HyUI) · [QuestLines GUI](https://www.curseforge.com/hytale/mods/questlines-gui) | Bibliotecas de UI | Consolidam a convenção da comunidade: reusar `Common.ui` (`@DecoratedContainer`, `@TextButton`), espaçamento consistente e separação clara entre página (`*Page.ui`) e linha repetível (`*Row.ui`). |
| **Aetherhaven** *(Todos os Direitos Reservados — só estudo)* | `/workspace/aetherhaven-ref` | Referência interna | Quadro de missões com barras segmentadas de XP, separadores visuais claros entre seções e listas de escolha de estilo com prévia visual. |
| **Hytale Modding Handbook — UI System** | [Documentação pública](https://inkthorne.github.io/hytale-modding-handbook/ui.html) | Referência técnica | Confirma suporte do `.ui` atual a `Group`, `Label`, `Button`, `TextButton`, `TextField`, `PatchStyle` (9-slice), `LayoutMode`, `ScrollBar` e atualização via `UICommandBuilder`. |

### 2.2 Referência de UI de colônia (MineColonies) e RPGs de gestão

No **MineColonies** (Minecraft) e em RPGs de gestão de vila, o jogador abre telas com muita frequência enquanto constrói ou resolve gargalos. O que funciona melhor:

- **Prefeitura (Town Hall) como hub central:** visão rápida de população, prédios, felicidade/saúde, alertas urgentes e atalhos diretos para Prédios, Colonos, Armazém, Bandeira, Planta e Log.
- **Inspetor de Prédio focado em ação:** nível atual → próximo nível, trabalhador alocado, barra de progresso da obra e **lista de materiais com marcação visual imediata** (verde ✓ quando tem no estoque, vermelho/âmbar ✗ quando falta).
- **Armazém dividido em Estoque + Pedidos:** o jogador precisa ver tanto o que tem guardado quanto o que os construtores/colonos estão pedindo agora.
- **Ficha de Colono em abas ou master-detail:** lista filtrável à esquerda + ficha à direita (Geral, Habilidades, Trabalho/Moradia) reduz cliques de vai-e-volta.
- **Log de Eventos escaneável:** filtros por tipo (Obras, Colonos, Recursos, Alertas) em chips no topo + ícone colorido à esquerda + timestamp curto + texto direto.
- **Editor de Bandeira visual:** grade de padrões (12 emblemas), duas fileiras de swatches de cor (primária e secundária) e **prévia grande em tempo real** do estandarte e do escudo.

---

## 3. Padrões recorrentes que o HyColonies deve adotar

1. **Moldura 9-slice com identidade:** nunca usar `Group` chapado com cor sólida (como os `.ui` atuais do mod fazem). Usar moldura 9-slice com borda dupla/chanfrada, cantoneiras e cabeçalho destacado.
2. **Cabeçalho fixo de 52–60px:** brasão/ícone da tela à esquerda, título em destaque + subtítulo de contexto (ex.: nome da colônia), e botão `X` (32×32) no canto superior direito.
3. **Abas de navegação claras:** abas no topo (ou coluna lateral em telas largas) com estado ativo destacado por cor + filete inferior/superior dourado, evitando empilhar 10 botões soltos.
4. **Cards e linhas com altura fixa (56–68px):** fundo levemente contrastado em relação ao painel principal, margem de 6–8px entre linhas, ícone 32×32 à esquerda, 2 linhas de texto no centro (título + subtítulo/status) e botão compacto à direita.
5. **Hierarquia de botões (3 níveis):**
   - *Primário* (ação principal da tela: Melhorar, Salvar Bandeira, Construir, Confirmar);
   - *Secundário* (navegação, atualizar, prévia, girar);
   - *Destrutivo* (Cancelar, Demolir, Limpar).
6. **Tipografia e densidade:** máximo de 3 tamanhos de fonte por tela (Título 20–22px, Seção/Card 15–16px, Corpo/Meta 12–13px); respiro interno de 16–20px nas bordas do popup; nunca encher mais de 75% da área com texto.
7. **Semântica de cor consistente (do `STYLE_GUIDE.md`):**
   - Ok / disponível: `#8FCB6B`
   - Atenção / em andamento: `#F3C969`
   - Erro / falta material / alerta: `#E06A5A`
   - Informação / destaque neutro: `#8FD3FE`
8. **Tooltips consistentes:** caixa escura com borda fina (1–2px) na cor de destaque da direção, título + descrição curta + custo/efeito.

---

## 4. Três direções de estilo propostas para o HyColonies

Todas respeitam o `STYLE_GUIDE.md` e foram renderizadas lado a lado em [`mockups/comparativo_direcoes.png`](mockups/comparativo_direcoes.png).

### Direção A — "Pergaminho & Madeira" (Vila Artesanal)
Inspirada em livros de registro de prefeitura e no visual clássico de gestão medieval/MineColonies.

| Elemento | Especificação / Hex |
|---|---|
| Moldura externa (9-slice) | Madeira escura entalhada `#3B2617` / `#6B4527`, filete interno `#9A6A3C`, cantoneiras de ferro `#4B4F57` |
| Fundo do popup | Pergaminho linho quente `#E6D6B0`, sombra interna `#D4BF90` |
| Cards / linhas de lista | Pergaminho claro `#EFE3C4` com borda `#B99E6B` (hover `#F6ECD2`) |
| Cabeçalho | Faixa de madeira `#4A2F1C` com título em ouro `#F5D07A` |
| Texto principal / secundário | Tinta escura `#2A1A10` / sépia `#634730` |
| Abas | Inativa `#CBB485` (texto `#4A2F1C`), ativa `#EFE3C4` com barra superior telha `#9C4332` |
| Botão primário / secundário / destrutivo | Musgo `#4E6B32` / Madeira `#7A502E` / Telha rubra `#9C4332` (texto `#FFF7E4`) |
| Campo de texto / filtro | Fundo `#F7EED7`, borda `#8A673D`, foco `#9C4332` |
| Tooltip | Fundo `#2A1A10`, borda `#C49A5E`, texto `#F5E9CE` |
| Ícones | Contorno `#2A1A10`, contraste alto sobre fundo claro |

- **Pontos fortes:** personalidade artesanal fortíssima; lembra um livro de registros da colônia.
- **Pontos de atenção:** telas muito densas (Armazém, Log) ficam mais claras/brilhantes sobre o jogo à noite, e contrastam mais fortemente com o inventário escuro nativo do Hytale.

### Direção B — "Hytale Nativo Dourado" (Painel Escuro Quente + Ouro) ⭐ RECOMENDADA
Evolui o `@DecoratedContainer` nativo do Hytale com aquecimento sutil de ardósia-carvão e acabamentos em ouro HyColonies (`#F5D07A`).

| Elemento | Especificação / Hex |
|---|---|
| Moldura externa (9-slice) | Ardósia-ferro `#2C3647` / `#10151D` com filete de ouro `#D4A84F` e cantoneiras `#F5D07A` |
| Fundo do popup | Ardósia quente profunda `#171D26` (95% opaco) |
| Cards / linhas de lista | Painel `#212A38` com borda `#344257` (hover `#2A3547`, borda `#B88B3B`) |
| Cabeçalho | Faixa `#1D2532` com divisor dourado `#B88B3B`, título `#F5D07A`, subtítulo `#9AA8B8` |
| Texto principal / secundário | Branco-gelo `#F2F5F9` / azul-cinza `#A9B8C9` |
| Abas | Inativa `#1B222E` (texto `#9AA8B8`), ativa `#273244` com barra inferior `#F5D07A` (texto `#F5D07A`) |
| Botão primário / secundário / destrutivo | Esmeralda-vila `#3E6B4F` (hover `#4E8562`) / Ardósia `#2E3A4D` / Telha rubra `#9C4332` |
| Botão nobre (Upgrade/Salvar) | Ouro escuro `#A67828` com borda `#F5D07A` e texto `#FFF8E6` |
| Campo de texto / filtro | Fundo `#11161E`, borda `#39485E`, foco `#F5D07A` |
| Tooltip | Fundo `#0F141C`, borda `#D4A84F`, texto `#F2F5F9` |
| Ícones | Contorno `#10151D` com leve brilho superior; cores de profissão e emblemas saltam no fundo escuro |

- **Por que recomendamos a Direção B:**
  1. **Encaixe perfeito no Hytale 0.8.3:** conversa diretamente com o HUD, inventário e os mods mais baixados do CurseForge (MMO Skill Tree, LevelingCore, EcoTale Quests).
  2. **Legibilidade superior em telas ricas em dados:** o fundo escuro destaca badges coloridos (`#8FCB6B`, `#F3C969`, `#E06A5A`), barras de progresso, ícones de blocos e a prévia da bandeira sem cansar a vista.
  3. **Funciona para todos os 5 estilos de cidade:** não parece "só floresta" nem "só medieval" — combina com Emerald Wilds, Howling Sands, Whisperfrost e Devastated Lands.
  4. **Implementação mais limpa no `.ui`:** reaproveita a geometria do `Common.ui` e exige apenas 1 conjunto enxuto de texturas 9-slice próprias.

### Direção C — "Bosque Kweebec" (Madeira Clara + Folhagem & Âmbar)
Inspirada diretamente nas casas Kweebec: madeira quente, cantos com folhas/musgo e brilho âmbar de lanterna.

| Elemento | Especificação / Hex |
|---|---|
| Moldura externa (9-slice) | Madeira clara/média `#6B4527` / `#9A6A3C`, contorno `#2A1A10`, detalhes de folhagem `#5E6E2A` / `#8A9A3E` nos cantos |
| Fundo do popup | Casca escura quente `#261E16` |
| Cards / linhas de lista | Madeira escura `#34291E` com borda `#57422D` (hover `#403224`) |
| Cabeçalho | Tronco `#3B2617` com filete âmbar `#FFB23A`, título `#FFB23A` |
| Texto principal / secundário | Linho claro `#F3E8D2` / palha `#C2AE8E` |
| Abas | Inativa `#2F241A`, ativa `#463524` com barra `#8A9A3E` e texto `#FFB23A` |
| Botão primário / secundário / destrutivo | Musgo vivo `#5E6E2A` / Madeira `#6B4527` / Telha `#9C4332` |
| Campo de texto / filtro | Fundo `#1C150F`, borda `#6B4527`, foco `#FFB23A` |
| Tooltip | Fundo `#1E1610`, borda `#8A9A3E`, texto `#F3E8D2` |
| Ícones | Contorno `#2A1A10`, tons quentes |

- **Pontos fortes:** muito charme e conexão direta com os colonos Kweebec.
- **Pontos de atenção:** identidade muito presa ao bioma de floresta; em colônias de Deserto (T2) ou Neve (T3) pode destoar do cenário. Pode virar um **tema opcional** no futuro, mantendo a Direção B como padrão.
