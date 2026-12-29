# Moradia por colono (estilo MineColonies) — estudo e desenho

Data: 29/12/2026. Só estudo: nenhum código Java foi alterado.
Fontes: código do MineColonies em `/workspace/hytale-deep-study/minecolonies` (estudado, não copiado), código atual do HyColonies, assets vanilla do Hytale 0.8.3 em `/workspace/hytale-assets/vanilla` e o servidor 0.8.3 decompilado em `/workspace/hycolonies-npc-study/dec2`.

---

## (a) Regras do MineColonies

### Como o cidadão ganha uma casa
- Cada prédio de moradia tem um módulo de moradia, `LivingBuildingModule` (`core/colony/buildings/modules/LivingBuildingModule.java`), que guarda a lista de moradores. A base comum `AbstractAssignedCitizenModule.assignCitizen` só aceita o cidadão se ele ainda não estiver na lista e se a casa não estiver cheia.
- Ao entrar, `LivingBuildingModule.onAssignment` grava a casa no cidadão (`setHomeBuilding`) e recalcula o limite de população. Ao sair, `onRemoval` limpa a casa.
- A casa "puxa" moradores sozinha: em `LivingBuildingModule.onColonyTick`, se a casa não está cheia e o modo automático vale (modo da casa `DEFAULT` com a opção da colônia `autohousing` ligada, que é o padrão em `BuildingModules`, ou modo `AUTO` da própria casa), ela percorre `citizenManager.getCitizens()` e pega todo cidadão que está **sem casa** (`getHomeBuilding() == null`), até encher.
- `CitizenManager` não tem um método próprio de atribuir residência. Ele só remove o cidadão de todos os módulos quando ele sai da colônia (`removeCivilian`) e calcula o máximo de cidadãos (`calculateMaxCitizens`: soma a capacidade das casas; casa `LOCKED` conta só quem já mora lá; prédios de guarda que moram no trabalho contam só os guardas contratados).

### Prioridade por profissão ou ordem
- **Não existe prioridade por profissão.** Nem o `LivingBuildingModule.onColonyTick` nem o `CitizenManager` ordenam por profissão. A casa pega os sem-casa na ordem em que `getCitizens()` devolve, que é a ordem de valores de um `HashMap` por id do cidadão (`CitizenManager.citizens`). Essa ordem não é garantida e não segue a ordem de chegada.
- A lembrança "o Construtor pega a primeira casa" **não se confirma no código**. O que existe de especial por profissão é outra coisa: guardas e aprendizes de guarda moram no próprio posto (`WorkAtHomeBuildingModule.assignCitizen`), que os tira da casa antiga.
- A única ordem explícita está na tela de atribuição manual (`WindowAssignCitizen.updateCitizens`): a lista de candidatos mostra primeiro os sem-casa, depois ordena pela distância até o trabalho. Isso é só ordem de exibição.

### Capacidade por nível
- Casa comum: `LivingBuildingModule.getModuleMax()` devolve **o nível do prédio**. `HomeBuildingModule.getMaxInhabitants` também usa o nível. Então Nv1 = 1, Nv2 = 2, Nv3 = 3, Nv4 = 4 (Nv5 = 5 no MineColonies).
- Taverna: `TavernLivingBuildingModule.getModuleMax()` = 4 se o nível for maior que 0, senão 0. Serve de abrigo, não de casa.
- Crianças ocupam vaga: ao nascer, a criança é posta numa casa com vaga (`ReproductionManager.trySpawnChild` usa `RegisteredStructureManager.getHouseWithSpareBed`, que devolve a primeira casa não travada com vaga).

### Quando há reatribuição
- **Casa nova ou upgrade:** a casa passa a ter vaga e, no tick dela, pega os sem-casa. Quem já tem casa **não** é mudado automaticamente.
- **Morte ou saída do cidadão:** `CitizenManager.removeCivilian` tira o cidadão de todos os módulos de atribuição, liberando a vaga.
- **Casa destruída:** `AbstractBuilding.onDestroyed` chama `onDestroyed` dos módulos; `AbstractAssignedCitizenModule.onDestroyed` remove todos os moradores, que ficam sem casa. `CitizenData.onRemoveBuilding` também limpa a casa.
- **Mudança manual:** `CitizenData.setHomeBuilding` tira o cidadão da casa anterior quando ele vai para outra.
- **Despejo:** o jogador remove o morador pela tela (abaixo).

### Quem não tem casa
- À noite vai para o "ponto de casa" (`CitizenData.getHomePosition`): a taverna, se houver uma construída; senão a Prefeitura; senão o centro da colônia. `EntityAISleep.walkHome` leva até lá; `findBedAndTryToSleep` só procura cama quando há casa, então o sem-casa não dorme em cama.
- Felicidade: `CitizenHappinessHandler` tem o modificador `HOMELESSNESS` (peso 3.0). Com casa, o valor é nível da casa / 3 (`ModHappinessFactorTypeInitializer`, função de moradia); sem casa, 0. Depois de 7 dias sem casa o cidadão reclama e depois de 14 dias passa a exigir casa (`HappinessConstants`). A fração de sem-casa também reduz o modificador social.

### Reatribuição manual pelo jogador
- Na casa, `WindowHutLiving` lista os moradores ("profissão: nome") com "moradores X/Y" e tem o botão de atribuir, que abre `WindowAssignCitizen`.
- `WindowAssignCitizen` tem duas listas: moradores atuais (botão para remover) e candidatos (botão para colocar). Os botões só ficam ativos quando a casa está em modo manual, ou em `DEFAULT` com o `autohousing` da colônia desligado. Em modo automático os botões ficam desativados com aviso.
- O pedido vai ao servidor por `HireFireMessage.onExecute`, que chama `assignCitizen` ou `removeCitizen` do módulo.

### Escolha da cama dentro da casa
- As camas da casa ficam registradas em `BedHandlingModule` (lista de posições, gravada no save).
- `EntityAISleep.findBedAndTryToSleep`: pega o **índice do cidadão na lista de moradores** da casa e usa a cama de mesmo índice na lista de camas. Se não houver cama para esse índice, ou se a cama estiver ocupada por alguém dormindo, usa a posição da casa. Não há reserva gravada por cidadão; a ligação é índice do morador → índice da cama.
- `CitizenSleepHandler.trySleep` só aceita se o bloco for cama, deita o cidadão e guarda a posição. Ao acordar, `BedHandlingModule.onWakeUp` libera as camas.

### O que a UI mostra
- Casa: lista de moradores com profissão e nome, contagem X/Y, botão de atribuir (`WindowHutLiving`).
- Tela de atribuição: candidatos com a distância da casa nova até o trabalho e a distância da casa atual, marcando quem está sem casa (`WindowAssignCitizen`).
- Prefeitura: configuração `autohousing` (`WindowSettings`) e aviso de população precisando de moradia nas estatísticas (`WindowStatsPage`). Não há uma aba "quem mora onde" na Prefeitura.

---

## (b) Adaptação proposta para o HyColonies

Estado atual:
- `ColonyBuilding.residentColonistIds` + `ColonistRecord.homeBuildingId`/`housingLevel`. Capacidade `ColonyBuilding.getHousingCapacity()` = nível (só HOUSE é residencial).
- `BuildingManager.autoAssignHousing` percorre os colonos na ordem do roster e, para cada um sem casa, pega a primeira casa residencial com vaga. É chamado quando uma casa termina ou sobe de nível (`completeOrder`) e na migração legada. Não há prioridade por profissão.
- `BuildingManager.assignResident` move o colono para a casa (tira da anterior). O inspetor da casa (`BuildingInspectorPage`) já lista moradores X/Y e oferece "Alocar" para qualquer colono, inclusive quem mora em outra casa; não há botão para tirar morador.
- `BedSleepPlanner.assign` dá camas aos moradores da casa na ordem da lista; `homelessInOwnHouse` faz o morador sem cama dormir dentro da casa. Quem não tem casa vai para a reunião noturna na fogueira da Prefeitura (`WorldProximityCoordinator`).
- Problema principal: **as plantas de casa têm só 1 cama por nível** (contado nos 3 variantes, Nv1..Nv4), mas a capacidade é o nível. Do Nv2 em diante faltam camas.

Proposta:
1. **Uma casa por colono, uma cama por morador.** Só moradores da casa dormem nas camas dela. A fonte de verdade passa a ser um registro de moradia (`HousingRegistry`) que mantém `residentColonistIds` e `homeBuildingId` sempre iguais.
2. **Sem prioridade por profissão**, como no MineColonies. Ordem determinística: colonos na ordem do roster (ordem de chegada), casas na ordem de registro, com as vagas preenchidas casa a casa. Como o Rômulo pediu o Construtor primeiro, a adaptação coloca os sem-casa com papel `BUILDER` antes dos demais, mantendo a ordem do roster dentro de cada grupo. Isso é uma regra nossa, não do MineColonies. O Construtor também "dorme primeiro" só no sentido de receber cama primeiro dentro da casa dele (ordem dos moradores com Construtor antes).
3. **Capacidade = nível** (1..4), igual ao MineColonies e ao código atual. A capacidade efetiva para dormir em cama é `min(nível, número de camas da planta)`.
4. **Reatribuição automática** dos sem-casa quando: casa nova termina, casa sobe de nível, casa é demolida (moradores ficam sem casa e são realocados se houver vaga), colono novo chega. Quem já tem casa não é movido automaticamente.
5. **Sem casa:** dorme na reunião noturna da fogueira da Prefeitura (já existe) e perde felicidade: −0,5 por dia sem casa até −2,0, recuperando quando ganha casa. Simples e visível.
6. **Manual:** no inspetor da casa, "Alocar" só para sem-casa por padrão, com opção "Trazer de outra casa"; botão "Tirar" para cada morador. Modo manual por casa (travar) fica para depois.
7. **Cama por morador:** índice do morador na lista da casa → cama de mesmo índice (ordem estável das camas da planta). Guardar o índice não é necessário; recalcular é determinístico.
8. **Registro "quem mora onde":** seção "Moradores" na Prefeitura (aba Prédios ou nova seção na lista de prédios) e no inspetor da casa; eventos no log.
9. **Placa com nomes** fora da casa (ver seção da placa).

---

## (c) Plano técnico

### Classes
- **Novo `core/housing/HousingRegistry`**: `reconcile(site)` (conserta inconsistências), `autoAssign(site)` (sem-casa → vagas, com prioridade do Construtor), `assign(site, houseId, colonistId, moverDeOutra)`, `unassign(site, colonistId)`, `residentsOf(site, house)`, `homeless(site)`, `bedIndexOf(site, colonistId)`. Devolve a lista de mudanças (mudou, saiu, ficou sem casa) para o log e a placa.
- **`BuildingManager`**: `autoAssignHousing`, `assignResident`, `unassignResident` passam a delegar ao `HousingRegistry`. `completeOrder` (casa concluída, upgrade, demolição) chama `reconcile` + `autoAssign`.
- **`ColonistFactory`/chegada de colonos**: após criar colono, chamar `autoAssign`.
- **`BedSleepPlanner`**: usar só `residentColonistIds` da casa (tirar o fallback por `homeBuildingId` depois da reconciliação); cama = índice do morador; morador sem cama dorme dentro da própria casa; quem não tem casa não entra no sono e vai para a reunião.
- **`BedSleepController`**: sem mudança de fluxo; ordem dos moradores com Construtor primeiro.
- **`ColonistDailyTick`**: penalidade de felicidade para sem-casa; `housingLevel` = 0 para sem-casa.
- **`core/eventlog/ColonyEventObserver`**: guardar por colono a casa anterior no snapshot e emitir eventos de moradia (categoria `COLONIST`).
- **UI**: `BuildingInspectorPage` (casa: botão "Tirar", separar sem-casa de "mora em outra casa"); nova `hytale/ui/ResidentsPage` ou seção na `BuildingListPage` com cada casa, X/Y e nomes, e a lista de sem-casa.
- **Novo `core/housing/HouseNameplateSpot`** + **`hytale/housing/HouseNameplateService`**: posição e texto da placa (abaixo).
- **Comando** `/hycolonies house` continua; acrescentar `/hycolonies unhouse`.

### Persistência e migração
- Não precisa de campo novo obrigatório: `residentColonistIds` e `homeBuildingId` já são salvos. Na carga (`ColonyPersistenceCodec`, junto de `migrateLegacySite`):
  - tirar ids de colonos que não existem mais e duplicados;
  - se o colono aponta para uma casa mas não está na lista dela, incluir se houver vaga;
  - se está em duas casas, manter a de `homeBuildingId`;
  - se a casa não existe ou não está pronta, deixar sem casa;
  - cortar excesso acima da capacidade (os últimos ficam sem casa);
  - depois `autoAssign` para os sem-casa.
- Saves da 0.1.6 em que todos já foram alojados continuam iguais, só passam a respeitar a cama por índice.

### Eventos do log (categoria Colonos)
- "Lira Sable mudou-se para a Casa (id), cama 2."
- "Bram Forge saiu da Casa (id)." / "… foi tirado da Casa (id) por <jogador>."
- "Nolan Reed está sem casa."
- "Casa (id) demolida: 3 moradores ficaram sem casa."

### Tela "Moradores"
- Prefeitura: lista por casa "Casa (variante) Nv N — X/N: nomes", depois "Sem casa: nomes". Clique abre o inspetor da casa.
- Inspetor da casa: moradores com "Tirar"; candidatos sem casa com "Alocar"; "mora em outra casa" com "Trazer".

### Placa com nomes fora da casa

O que o Hytale 0.8.3 oferece:
1. **Texto editável no bloco de placa: não existe.** `Furniture_Village_Sign` é só modelo decorativo (`Sign_Side`, `VariantRotation NESW`, interações padrão `Block_Primary`/`Block_Secondary`). Os 40 itens da categoria `Furniture.Signs` também não têm texto. Os componentes de bloco registrados pelo servidor são só `LaunchPad`, `RespawnBlock`, `BlockMapMarker` e `ItemContainerBlock`; nenhum guarda texto de placa. `BlockMapMarker` tem um nome, mas ele aparece no mapa, não no bloco.
2. **Nameplate de entidade:** o componente `Nameplate` (texto + cor) é persistente e aparece flutuando acima da entidade, e o HyColonies já usa nos colonos (`ColonistNameplateSync`). Mas não achei modelo invisível nos assets vanilla, então o corpo da entidade apareceria. Também não confirmei se o nameplate aceita várias linhas.
3. **Texto de debug:** o pacote `DisplayDebug` tem a forma `Text`, mas é por jogador, temporário e de depuração. Não serve como placa permanente.
4. **Interação:** `UseBlockEvent.Pre` já é usado pelo mod (`ColonyPermissionUseBlockSystem`) e dá a posição do bloco. Dá para mandar mensagem ao jogador (`player.sendMessage`) ou abrir uma UI.

**Recomendação:** manter o bloco `SIGN` (`Furniture_Village_Sign`) como placa física e, quando o jogador interagir com a placa de uma casa, mostrar no chat (e depois numa UI pequena) "Casa — Moradores (X/N): nomes" ou "Casa vazia". É a única opção que funciona sem asset novo e sem entidade visível. Um nameplate flutuante fica como melhoria futura, só se aparecer um modelo invisível ou se o Arteiro aceitar um pequeno suporte visível.

**Char e FACE:** não precisa de char novo. Usar o `SIGN:FACE` que já existe e já está nas plantas das casas. Se o Arteiro preferir separar a placa de moradores de outras placas decorativas, `NAMEPLATE:FACE` pode ser aceito como apelido de `SIGN` no parser, com o mesmo bloco e a mesma orientação. FACE = direção para onde a frente da placa aponta, **para fora da parede**: fachada sul → `SIGN:S`. Sem FACE, `PanelOrientation` já orienta a placa pela parede.

**Posição:** a célula do `SIGN` da planta, se houver. Hoje as casas têm SIGN em parte dos níveis (cottage Nv1, Nv2, Nv4; l_shape Nv2..Nv4; manor Nv1, Nv2), na parede ao lado da porta, um bloco ao lado do batente, em y+2. Se não houver SIGN, o código escolhe a célula na parede externa ao lado da porta, a 1 bloco do batente, no lado **oposto ao estandarte** (`ColonyBannerSpot`), a y+2 (y+1 se ali não houver parede), e coloca o SIGN ali. A posição respeita rotação e espelho.

**Limite prático:** no máximo 4 moradores (casa Nv4). Os nomes gerados têm até 14 caracteres ("Garrick Oakhart" tem 15). Na mensagem: uma linha com os nomes separados por vírgula, até ~70 caracteres. Se um dia houver nameplate, usar um nome por linha (até 4 linhas) ou só o primeiro nome.

### Sono por cama própria
- À noite, cada morador vai para a cama de índice igual ao seu na lista da casa. Morador sem cama (planta com menos camas que o nível) dorme dentro da própria casa. Sem casa: fogueira da Prefeitura.
- Ninguém dorme em cama de casa onde não mora.

---

## (d) Testes a escrever
1. Capacidade = nível para HOUSE Nv1..Nv4; 0 para prédio não residencial ou casa em obra.
2. `autoAssign`: sem-casa entram nas vagas; quem já tem casa não muda; Construtor sem casa entra antes dos outros.
3. Casa nova concluída e upgrade realocam só os sem-casa.
4. Demolição deixa moradores sem casa, registra evento e realoca se houver vaga.
5. `assign` manual move de outra casa; `unassign` deixa sem casa; casa cheia recusa.
6. Reconciliação de save antigo: duplicado, id inexistente, casa inexistente, excesso de capacidade, `homeBuildingId` sem lista.
7. `BedSleepPlanner`: morador i → cama i; morador de outra casa nunca recebe cama; sem casa fica fora do sono e vai para a reunião.
8. Felicidade cai para sem-casa e volta ao ganhar casa.
9. Eventos do log: mudou-se, saiu, sem casa, sem duplicar na carga.
10. Placa: usa o SIGN da planta; sem SIGN, fica ao lado da porta oposto ao estandarte, com rotação e espelho; texto com 0..4 nomes.
11. Plantas: cada casa Nv N tem pelo menos N camas (teste de blueprint).

---

## (e) Formato para o Arteiro nas plantas
- **Camas:** casa de nível N precisa de **N camas** (BED ou BED_CRUDE), cada uma com a área real livre (BED 2x3, BED_CRUDE 1x2, no sentido do FACE) e acesso livre ao lado.
  - Nv1: 1 cama; Nv2: 2; Nv3: 3; Nv4: 4.
  - Hoje todas as casas têm 1 cama por nível, então faltam 1, 2 e 3 camas nos Nv2, Nv3 e Nv4 de cada variante (cottage, l_shape, manor).
  - Se não couber, o morador sem cama dorme no chão da casa; o ideal é ter todas.
- **Placa:** manter `SIGN:FACE` na parede externa ao lado da porta, a 1 bloco do batente, no lado oposto ao BANNER, com FACE apontando para fora da parede. Colocar em todos os níveis das casas. Não precisa de char novo; `NAMEPLATE:FACE` só se quiser separar, e aí será apelido de SIGN.
- Não colocar nada na frente da placa (planta, cerca, estandarte) para o jogador conseguir interagir.
