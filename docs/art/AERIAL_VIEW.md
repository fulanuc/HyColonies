# Visão Aérea — Estudo do Aetherhaven e Especificação do HyColonies

> **Finalidade:** Estudo técnico de como o motor do **Hytale 0.8.3** permite uma visão aérea ("visão de pássaro" / *bird's-eye view*) com câmera incorpórea destacada do corpo do jogador, tomando como referência de estudo o comportamento do mod Aetherhaven (Todos os Direitos Reservados — nenhum código ou asset foi copiado) e definindo a especificação original do **HyColonies** e a lista de tarefas para implementação em Java.

---

## 1. Como a câmera incorpórea funciona no Hytale 0.8.3 (seção principal)

Na visão aérea de posicionamento estudada no Aetherhaven, **o mundo inteiro continua visível** (terreno, colonos, outras entidades e **o próprio corpo do jogador parado lá embaixo no chão, visto de cima**). O que fica **incorpóreo** é a **câmera**: ela se separa do corpo do jogador e sobrevoa o terreno como um pássaro, **sem renderizar a mão nem o item equipado (cane/cajado) na tela**.

### 1.1 Destacando a câmera do corpo (`SetServerCamera` + `ServerCameraSettings`)

O Hytale 0.8.3 oferece o pacote `com.hypixel.hytale.protocol.packets.camera.SetServerCamera` com `ClientCameraView.Custom`, que aceita um objeto `ServerCameraSettings`. Os campos que produzem a câmera de pássaro incorpórea são:

| Campo de `ServerCameraSettings` | Valor / Comportamento | Efeito no cliente |
|---|---|---|
| `isFirstPerson` | `false` | **Desliga a câmera em primeira pessoa.** Remove a mão e o item equipado da tela e faz o modelo 3D do próprio jogador renderizar normalmente no mundo, lá embaixo no chão. |
| `positionDistanceOffsetType` | `PositionDistanceOffsetType.DistanceOffset` | Diz ao cliente para posicionar a câmera recuada a `distance` blocos a partir de um ponto focal deslocado do jogador. |
| `positionOffset` | `new Position(focusX - playerX, focusY - playerY, focusZ - playerZ)` | **Separa o ponto focal da câmera do corpo do jogador.** Alterar `positionOffset` move a câmera livremente pelo mapa (panorâmica / acompanhamento do diagrama) enquanto o corpo permanece imóvel no chão. |
| `distance` | `12f` a `48f` (padrão `20f`, zoom em passos de `4f`) | Altura/afastamento da câmera ao longo do eixo oposto à direção de visão (zoom in / zoom out). |
| `rotationType` | `RotationType.Custom` | Trava a rotação da câmera no ângulo definido pelo servidor. |
| `rotation` | `new Direction(0f, pitch, 0f)` | Olhando para o norte (`yaw = 0`), com inclinação (`pitch`) em 3 estágios cicláveis: **-90°** (`-π/2`, reto para baixo), **-60°** e **-40°** (visão inclinada para ver fachadas e telhados). |
| `positionLerpSpeed` / `rotationLerpSpeed` | `0.10f` / `0.12f` | Interpolação suave no cliente a cada passo de pan, zoom ou troca de ângulo, evitando saltos secos. |
| `displayCursor` / `displayReticle` | `true` / `false` | Mostra o cursor (ou mantém a mira oculta no modo aéreo) e limpa o centro da tela. |
| `sendMouseMotion` | `true` | Permite ao servidor receber movimento do cursor quando necessário. |
| `mouseInputType` / `planeNormal` | `MouseInputType.LookAtPlane` / `Vector3f(0, 1, 0)` | Projeta o raio do mouse sobre o plano horizontal do terreno. |
| `movementForceRotationType` | `MovementForceRotationType.Custom` | Alinha a orientação de movimento ao referencial da câmera. |
| `eyeOffset` | `true` | Usa a altura dos olhos como origem do deslocamento. |

### 1.2 O que acontece com o corpo do jogador

- **Modelo e visibilidade:** O jogador **não** é colocado em modo espectador, **não** recebe invisibilidade e **não** é escondido via `HiddenPlayersManager`. Seu corpo permanece no chão, visível para si mesmo (visto de cima pela câmera aérea) e para os demais jogadores na região.
- **Congelamento no chão:** Enquanto o jogador está no modo de mover o diagrama ou na visão aérea, o servidor zera os campos de `MovementSettings` via `MovementManager`:
  - `baseSpeed = 0f`
  - `jumpForce = 0f`
  - `horizontalFlySpeed = 0f`
  - `verticalFlySpeed = 0f`
  - seguido de `movementManager.update(playerRef.getPacketHandler())`.
- **Reverificação por tick:** Um `EntityTickingSystem` checa a cada tick se outro sistema redefiniu as velocidades; se sim, reaplica o congelamento (sempre agendado com `CommandBuffer.run(...)` para não mutar o `Store` durante o tick).
- **Vulnerabilidade e combate:**
  - No sistema de posicionamento de prédios do Aetherhaven, o corpo fica fisicamente no mundo e não há cancelamento automático de dano durante o posicionamento.
  - Já no modo comandante RTS do Aetherhaven (outro subsistema distinto, que usa voo criativo + `HiddenPlayersManager.hidePlayer`), há um `DamageEventSystem` no grupo `DamageModule.get().getFilterDamageGroup()` que cancela dano de NPC.
  - **No HyColonies**, já existe o `BirdEyeCombatDamageSystem` + `CombatGuardTracker`: receber dano durante a visão aérea **encerra imediatamente a sessão**, devolve a câmera ao corpo e aplica cooldown de combate (evitando uso como exploit em PvP/PvE). Essa proteção é superior para sobrevivência e deve ser mantida.

### 1.3 Como a câmera volta para o corpo (restauração limpa)

Ao sair da visão aérea (confirmar, cancelar, trocar de item na mão, voltar para o modo andar, levar dano, desconectar ou desligar o servidor):

1. Envia `new SetServerCamera(ClientCameraView.Custom, false, null)` com `writeNoCache`, devolvendo imediatamente a câmera padrão (1ª ou 3ª pessoa, com mão e item visíveis de novo).
2. Chama `movementManager.resetDefaultsAndUpdate(ref, accessor)` para devolver velocidade de caminhada, pulo e voo ao padrão.
3. Limpa os wireframes (`ClearDebugShapes`) e remove/despawna o holograma do prédio.
4. Remove o `CustomUIHud` da visão aérea.

---

## 2. Estudo completo do fluxo de posicionamento no Aetherhaven

### 2.1 Entrada, modos e saída

- **Entrada:** Segurar a ferramenta de posicionamento na mão principal ativa uma sessão controlada por teclado (sem abrir uma página fullscreen que trave o mundo).
- **Três modos de operação:**
  1. **Andar (`WALK`):** Câmera normal do jogador; WASD anda livremente pelo terreno para inspecionar de perto; o fantasma do prédio fica parado no lugar (uma tecla puxa o fantasma para a frente do jogador).
  2. **Mover (`MOVE`):** Jogador congelado no chão com câmera normal; WASD move o fantasma do prédio bloco a bloco.
  3. **Visão Aérea (`OVERHEAD`):** Jogador congelado no chão (visível de cima), câmera destacada sem mão/item, WASD move o fantasma do prédio, setas movem a panorâmica da câmera (`pan`), `+`/`-` ajustam o zoom (`distance`), e a tecla de câmera cicla os 3 ângulos (`-90°`, `-60°`, `-40°`) e depois volta para a visão normal.
- **Saída:** Tecla de cancelar, confirmar a construção, guardar a ferramenta (trocar o slot da mão), ou desconectar (`RefSystem.onEntityRemove`).

### 2.2 Captura de teclas sem abrir janela modal

Um grande diferencial do Hytale 0.8.3 usado no Aetherhaven é o sistema nativo de **Input Actions**:
- Cada ação é declarada em `Server/InputActions/<Mod>_<Acao>.json` com `Name`, `Description` e `Keycode` padrão (rebindável pelo jogador em *Settings → Controls*).
- O plugin registra listeners para `PlayerInputActionEvent.Started`, `Completed` e `Canceled`.
- Teclas mantidas pressionadas (WASD, Setas, Subir/Descer, Zoom) acumulam repetição contínua a cada tick, movendo o diagrama ou a câmera de forma fluida.
- A interface visível durante a visão aérea é um **`CustomUIHud`** (registrado via `player.getHudManager().addCustomHud(...)`) no canto superior esquerdo — **não** uma `InteractiveCustomUIPage` modal. Assim o jogador controla tudo pelo teclado sem perder o foco do mundo nem ter o cursor preso a botões de "Norte/Sul/Leste/Oeste".

### 2.3 Preview fantasma, wireframe e vizinhos

O Aetherhaven combina duas técnicas nativas do Hytale 0.8.3:
1. **Holograma 3D real do prédio (`PersistentPrefabPreview`):** Entidade de mundo criada via `PersistentPrefabPreview.spawn(store, position, rotation, browsableKey, visibleLayerCount, biomeTint, waterTint)`. Renderiza os blocos e fluidos translúcidos do prédio no mundo (visível inclusive para outros jogadores próximos, com sincronização periódica). Para entidades internas de prefab, complementa com `ShowTriggerVolumePastePrefabPreview` por jogador.
2. **Contorno / Wireframe (`DisplayDebug`):** Usa `DisplayDebug(DebugShape.Cylinder)` com `DebugUtils.FLAG_NO_WIREFRAME` para desenhar cilindros finos (0,04 de espessura) nas 12 arestas da caixa delimitadora:
   - **Válido:** cor clara (branco no Aetherhaven; no HyColonies mantemos **verde**).
   - **Inválido:** **vermelho** (`COLOR_RED`).
   - **Prédios vizinhos existentes:** **prata** (`COLOR_SILVER`, até os 24 mais próximos), permitindo alinhar ruas e lotes.

### 2.4 Validação, rotação e altura

- **Rotação:** Passos de 90° (tecla `R`).
- **Ajuste de altura (Y):** Teclas `E` (subir) e `Q` (descer), além de snap inicial ao piso do terreno.
- **Validação em tempo real:** Verifica permissão na cidade, limites do território, sobreposição com outros lotes/prédios e regras específicas de terreno/água. Enquanto inválido, o contorno fica vermelho e o HUD exibe o motivo exato.
- **Confirmação em dois passos (opcional em realocação):** Evita confirmar por acidente; no primeiro aperto arma, no segundo confirma.

### 2.5 Fundação e território

No Aetherhaven, a criação/realocação de cidade usa validação de área contra o território reivindicado e exibe os limites dos lotes existentes em prata. Para fundação de colônia, mostrar o perímetro do território inicial (ou raio de influência do City Cane) em contorno no chão dá clareza imediata ao jogador.

### 2.6 Limitações conhecidas do motor (Hytale 0.8.3)

- `ServerCameraSettings` **não possui projeção ortográfica** — a câmera aérea é sempre perspectiva.
- O cliente interpola `positionOffset` e `rotation`, portanto atualizações muito espaçadas parecem travadas; atualizações contínuas com `lerp` entre `0.10` e `0.14` ficam macias.
- `PersistentPrefabPreview` exige um `browsableKey` de prefab registrado (para diagramas procedurais/em memória do HyColonies, o fallback são blocos de preview ou exportação em cache de prefab).
- Em cavernas/subsolo, uma câmera a 20–48 blocos de altura entra no teto se não houver **clamp de teto** (recurso que o HyColonies já tem e é uma vantagem sobre o Aetherhaven).

---

## 3. Comparação: o que o HyColonies já tem hoje vs. o que falta

Análise do código atual em `/workspace/hycolonies/src/main/java/com/hycolonies/hytale/`:

| Aspecto | HyColonies hoje | Aetherhaven (referência) | Gap / O que melhorar no HyColonies |
|---|---|---|---|
| **Câmera destacada (`isFirstPerson = false`)** | `BirdEyeCameraRig` já envia `SetServerCamera` com `isFirstPerson = false`, `DistanceOffset`, `positionOffset`, `pitch = -π/2` e **clamp de teto** para cavernas. | Igual na base, mas com **3 ângulos de pitch** (`-90°`, `-60°`, `-40°`), **zoom dinâmico** e **pan livre** separado da âncora. | Adicionar ciclo de inclinação (`-90°/-60°/-40°`), zoom (`+`/`-`) e pan livre com setas, mantendo o clamp de teto. |
| **Corpo parado no chão** | `BirdEyePlacementController` abre uma `InteractiveCustomUIPage` (`BirdEyePlacementPage`), que trava o jogador por ser modal, mas **não** congela `MovementSettings` para permitir modo HUD sem modal. | Congela `MovementSettings` (`baseSpeed = 0`, `jumpForce = 0`, `flySpeed = 0`) e usa **`CustomUIHud`** em vez de página modal. | Migrar o controle da visão aérea de `InteractiveCustomUIPage` (botões Norte/Sul/Leste/Oeste) para **`CustomUIHud` + `PlayerInputActionEvent`** (WASD, Setas, R, Q/E, C, +/-, Y, Del). |
| **Fluxo de entrada pelo City Cane** | No `CityCaneMenuPage`, "Fundar Nova Colônia" chama `birdEyePlacement.begin(...)`, mas **"Construir Prédio"** ainda abre `BuildingListPage` (lista) em vez de entrar direto na visão aérea com seletor de diagrama. | Ferramenta na mão abre direto o posicionamento com troca rápida de prédio (`[` / `]`). | Fazer **"Construir Prédio"** e **"Fundar Nova Colônia"** abrirem a visão aérea; na visão aérea, permitir trocar o **diagrama** (prédio e variante) sem sair da câmera. |
| **Preview do prédio** | `BirdEyeWireframePreview` desenha apenas wireframe (`DisplayDebug`) da caixa e do raio. `BuildingPreviewRenderer` existe como interface, mas a visão aérea ainda não mostra o **holograma 3D do diagrama** nem os **vizinhos em prata**. | Holograma 3D real (`PersistentPrefabPreview`) + caixa verde/vermelha + vizinhos em prata. | Renderizar o **holograma 3D do diagrama** (nível final ou Nv1 com opção) + caixa verde/vermelha + contornos prateados dos prédios já existentes na colônia. |
| **Alternar câmera / inspecionar a pé** | Não existe modo `WALK` dentro da sessão; se fechar a página, cancela tudo. | Tecla `T` alterna Andar/Mover; tecla `C` cicla Visão Normal ↔ Aérea (-90° / -60° / -40°). | Permitir alternar entre **Visão Aérea** e **Inspecionar a pé** mantendo o diagrama posicionado no chão. |
| **Proteção contra combate / desconexão** | Já tem `BirdEyeCombatDamageSystem` (cancela visão aérea ao levar dano + cooldown) e `PlayerDisconnectEvent`. | Não cancela posicionamento ao levar dano (só no RTS). | **Manter** a proteção de combate do HyColonies e garantir `resetDefaultsAndUpdate` + `ClearDebugShapes` + remoção do HUD em todos os caminhos de saída. |

---

## 4. Especificação da Visão Aérea do HyColonies

### 4.1 Direção e identidade (diferenças propositais do Aetherhaven)

O HyColonies adota a mesma sensação fluida de **câmera de pássaro incorpórea** (corpo visível lá embaixo, sem mão nem City Cane na tela, controle por teclado e HUD discreto), mas com identidade e regras próprias:
- **Terminologia em jogo:** sempre usar **"diagrama"** (nunca *"blueprint"*), em português com acentuação completa.
- **Visual "Hytale nativo com dourado":** painel compacto em azul-ardósia escuro (`#171d26` / `#212a38`) com título e destaques em dourado (`#f5d07a`), válido em verde (`#8fcb6b`), inválido em vermelho (`#e06a5a`).
- **Tiers do City Cane (T1–T4):** o alcance máximo da câmera (`maxRadius`) e a altura máxima (`maxCameraHeight`) escalam conforme o tier do City Cane na mão.
- **Clamp de teto subterrâneo:** mantido do `BirdEyeCameraRig` para colônias em cavernas ou encostas.
- **Anti-exploit de combate:** mantido do `BirdEyeCombatDamageSystem` (dano encerra a visão aérea e devolve a câmera ao corpo).

### 4.2 Fluxo de uso com o City Cane na mão

1. **Pré-requisito:** O jogador precisa estar segurando um **City Cane (T1–T4)** na mão principal. Sem o cane, os botões **"Fundar Nova Colônia"** e **"Construir Prédio"** ficam desabilitados (cinza, sem interação) e o atalho informa: *"Segure o City Cane para abrir a visão aérea."*
2. **Entrada pela Prefeitura / Menu do City Cane:**
   - **"Fundar Nova Colônia":** fecha o menu e abre a visão aérea no modo **Fundação**, já com o diagrama da **Prefeitura Nv1** centralizado na frente do jogador e o **círculo/perímetro do território inicial** desenhado em dourado/verde no chão.
   - **"Construir Prédio":** fecha o menu e abre a visão aérea no modo **Construção**, já posicionando o primeiro diagrama disponível (ou o último escolhido) e permitindo alternar o diagrama e a variante diretamente na visão aérea.
3. **Na visão aérea (câmera incorpórea):**
   - O corpo do jogador fica parado no chão (movimento congelado), visível de cima, junto com os colonos e demais entidades do mundo.
   - A câmera fica em `isFirstPerson = false` (sem mão, sem City Cane na tela), focada no diagrama.
   - **Controles por teclado** (rebindáveis em *Configurações → Controles* via `Server/InputActions/HyColonies_*.json`):
     - `W A S D`: move o diagrama no plano horizontal (respeitando o passo atual: 1 bloco, ou 4 blocos com alternador).
     - `Setas (↑ ↓ ← →)`: desloca a panorâmica da câmera (`pan`) livremente pelo entorno, mantendo o corpo no chão.
     - `R`: gira o diagrama em 90° no sentido horário.
     - `Q` / `E`: baixa ou sobe a altura (Y) do diagrama (com botão/tecla de re-encostar no chão).
     - `+` / `-`: aproxima ou afasta a câmera (zoom dentro do limite do tier do City Cane e do teto).
     - `C`: cicla o ângulo da câmera: **Topo (-90°)** → **Inclinado (-60°)** → **Perspectiva (-40°)** → **Visão do Jogador (Inspecionar a pé)**.
     - `[` / `]`: troca o **diagrama** (Casa, Cabana do Construtor, Fazenda, Lenhador, Armazém...) e a variante (ex.: *Chalé*, *Em L*, *Casarão*).
     - `Y` (ou `Enter`): **Confirmar** posicionamento (cria a colônia ou enfileira a obra do diagrama).
     - `Del` (ou `Esc` / trocar de item): **Cancelar** e sair da visão aérea.
4. **Feedback visual no mundo:**
   - **Holograma 3D** do diagrama escolhido no local e rotação atuais.
   - **Caixa delimitadora (`DisplayDebug`):** **verde** (`#8fcb6b`) quando válido, **vermelha** (`#e06a5a`) quando inválido (exibindo no HUD o motivo: fora do alcance do cane, sobreposição com outro prédio, água profunda, terreno bloqueado ou fora do território).
   - **Prédios existentes da colônia:** contornos discretos em **prata** (até os 24 mais próximos) para facilitar alinhamento de ruas e lotes.
   - **Modo Fundação:** anel/perímetro no chão indicando a borda do território da nova colônia.
5. **Saída e restauração:**
   - Ao confirmar, cancelar, trocar de item na mão, levar dano ou desconectar: restaura `SetServerCamera(Custom, false, null)`, restaura `MovementSettings`, limpa os `DisplayDebug` e o holograma, remove o `CustomUIHud` e envia mensagem curta no chat (ex.: *"Diagrama posicionado: Casa (Chalé) em X 124, Y 68, Z -42."*).

### 4.3 Layout da UI na visão aérea (`HyColoniesAerialHud.ui`)

- **Tipo:** `CustomUIHud` (não bloqueia teclado/mundo, sem escurecer a tela).
- **Posição:** canto superior esquerdo (`Left: 20, Top: 24, Width: 336`), deixando mais de 80% da tela livre para ver a vila e o terreno.
- **Blocos internos (estilo `HyColoniesTheme.ui`):**
  1. **Cabeçalho:** ícone do City Cane + título dourado (`"VISÃO AÉREA — CONSTRUIR"` ou `"VISÃO AÉREA — FUNDAR COLÔNIA"`) + badge do tier do cane (ex.: `T2 · Raio 48m`).
  2. **Cartão do Diagrama:** nome do diagrama e variante (ex.: `Casa — Chalé (9×9)`), setas/teclas `[` `]` para trocar, rotação (`Sul · 0°`) e coordenadas `X / Y / Z`.
  3. **Faixa de Status:** verde (`"Local válido — pronto para confirmar"`) ou vermelha com motivo específico (`"Sobrepõe o Armazém"`, `"Fora do raio do City Cane"`).
  4. **Lista compacta de atalhos:** pílulas de tecla (`WASD`, `Setas`, `R`, `Q/E`, `C`, `+/-`, `[` `]`, `Y`, `Del`) com legenda curta em português.
  5. **Barra inferior discreta (canto inferior central):** indicador do ângulo atual da câmera (`Topo -90°` / `Inclinado -60°` / `-40°`) e lembrete `"Corpo no chão · Câmera livre"`.

---

## 5. Lista objetiva de tarefas de código para o Codeiro

1. **Declarar Input Actions do Hytale 0.8.3 (`Server/InputActions/HyColonies_*.json`):**
   - Criar os JSONs de ação (`HyColonies_Nudge_Forward/Back/Left/Right`, `HyColonies_Pan_Forward/Back/Left/Right`, `HyColonies_Rotate`, `HyColonies_Raise`, `HyColonies_Lower`, `HyColonies_Camera`, `HyColonies_Zoom_In/Out`, `HyColonies_Diagram_Prev/Next`, `HyColonies_Confirm`, `HyColonies_Cancel`) e traduções em pt-BR.
   - Registrar via `plugin.registerInputAction(PlayerInputActionEvent.Started/Completed/Canceled.class, ...)` com um roteador de sessão e repetição contínua para teclas seguradas.
2. **Evoluir `BirdEyeCameraRig.java`:**
   - Adicionar suporte aos 3 ângulos de `pitch` (`-π/2`, `-60°`, `-40°`), `distance` ajustável (zoom dentro do `maxCameraHeight` do tier e do clamp de teto) e `panOffsetX/Z` independente da âncora do diagrama.
   - Manter `isFirstPerson = false`, `PositionDistanceOffsetType.DistanceOffset`, `positionOffset = focus - playerPos`, `positionLerpSpeed = 0.10f`, `rotationLerpSpeed = 0.12f`.
3. **Congelamento limpo do corpo e modo inspecionar a pé:**
   - Criar `BirdEyeControlSystem extends EntityTickingSystem<EntityStore>` que:
     - Verifica se o jogador ainda segura o City Cane; se soltar, encerra a sessão.
     - No modo aéreo, zera `MovementSettings` (`baseSpeed`, `jumpForce`, `horizontalFlySpeed`, `verticalFlySpeed`) via `MovementManager.update(packetHandler)` dentro de `CommandBuffer.run`, mantendo o corpo visível no chão.
     - No modo `WALK` (quando `C` cicla para a visão do jogador), restaura câmera e movimento sem encerrar a sessão nem apagar o diagrama.
     - Ao sair (confirmar, cancelar, dano no `BirdEyeCombatDamageSystem`, desconexão), garante `resetDefaultsAndUpdate` + `SetServerCamera(Custom, false, null)` + `ClearDebugShapes` + remoção do HUD.
4. **Substituir a página modal por `CustomUIHud` (`BirdEyeHud.java` + `HyColoniesAerialHud.ui`):**
   - Trocar `BirdEyePlacementPage` (`InteractiveCustomUIPage`) por um `CustomUIHud` gerenciado via `player.getHudManager().addCustomHud / removeCustomHud`, atualizando somente quando o estado da sessão mudar.
   - Arteiro entrega o layout `.ui` correspondente assim que os IDs de elementos forem combinados.
5. **Integrar "Construir Prédio" no `CityCaneMenuPage.java`:**
   - Fazer o botão **"Construir Prédio"** fechar o menu e chamar `birdEyePlacement.beginBuilding(...)` diretamente na visão aérea, carregando a lista de diagramas disponíveis para ciclar com `[` e `]`.
   - Garantir que **"Fundar Nova Colônia"** e **"Construir Prédio"** fiquem desabilitados (cinza) quando não houver City Cane na mão.
6. **Preview 3D do diagrama + vizinhos em prata (`BirdEyeWireframePreview` / `BuildingPreviewRenderer`):**
   - Adicionar contornos em prata (`DebugUtils.COLOR_SILVER`) dos prédios existentes da colônia (até os 24 mais próximos) e anel de borda do território no modo Fundação.
   - Integrar o holograma 3D do diagrama usando `PersistentPrefabPreview.spawn(...)` (exportando/registrando o `browsableKey` dos diagramas do HyColonies) ou fallback de blocos translúcidos via `BuildingPreviewRenderer`, limpando a entidade ao mover/sair.
7. **Textos e validação:**
   - Padronizar todos os textos da visão aérea com **"diagrama"** (sem *"blueprint"*) e acentuação completa em português (`Prédios`, `Colônia`, `chão`, `Âncora`, `Válido`).
