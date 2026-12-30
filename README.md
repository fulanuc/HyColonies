# HyColonies (Standalone para Hytale 0.8.x)

Plugin server-side **100% clean-room e standalone** (licença MIT) para **Hytale `0.8.x`**, combinando simulação regional de mundo vivo com **construção física incremental**, **NPCs vivos**, **descoberta automática por exploração**, **teleporte** e **painel de UI nativo dentro do jogo**.

## Arquitetura

### 1. Motor de Mundo Vivo (`com.hycolonies.core.*`)
- **Registro de Sítios (`ColonyWorldRegistry`, `ColonySite`, `SiteOriginType`):** suporta `ABANDONED_RUIN` (sorteio determinístico SplitMix64 por seed + coordenadas, padrão `30%`), `NATIVE_VILLAGE` e `PLAYER_COLONY`, persistindo inclusive `lastBuiltStage` para evitar reconstruções redundantes.
- **Máquina de Revitalização (`RevitalizationEngine`, `ColonyStage`):** `DORMANT_RUIN` → `SELECTED_FOR_REVIVAL` → `PIONEERS_ARRIVED` → `REBUILDING_HALL` → `BUILDING_WORKSHOPS` → `ESTABLISHING_WAREHOUSE` → `THRIVING_COLONY`, além de `FAILED_RUIN` com falha configurável e recuperação após cooldown.
- **Economia, Especializações e População Dual (`ColonySpecialization`, `ColonyEconomyState`):** `FARMING`, `MINING`, `LOGGING`, `SMITHING`, `TRADE_HUB` e `MIXED`; população `nativeResidents` + `colonists`; 7 funções de trabalhadores; estoques e preços por escassez; tesouro em `HyCoins`.
- **Caravanas, Diplomacia e Ameaças (`CaravanSystem`, `DiplomacyManager`, `ThreatDirector`):** rotas automáticas entre especializações, reputação entre pares (`-100` a `+100`, de `HOSTILE` a `ALLIED` com reforços aliados) e invasões dinâmicas (`BANDIT_RAID`, `RIVAL_SKIRMISH`, `BEAST_INCURSION`, `SIEGE_WARBAND`).
- **Coordenador Global de Tempo e Persistência (`WorldTimeCoordinator`, `ColonyPersistenceCodec`):** ticks diários, *catch-up* (`advanceToDay`), reconciliação idempotente (`reconcileOnVisit`) e salvamento atômico em `world-colonies.json`.

### 2. Camada Física, Visual e de Plugin Hytale `0.8.x` (`com.hycolonies.hytale.*`)
Compilado diretamente contra `com.hypixel.hytale:Server:0.8.3` (`https://maven.hytale.com/release`) com `"IncludesAssetPack": true` no `manifest.json`:
- **Construção Física Incremental (`SettlementBuilder`):** escreve blocos com segurança na thread do `World` via `BlockOperations.setBlock` + `HeightmapColumn` e resolve blocos nativos via `BlockType.getAssetMap()`:
  - `PIONEERS_ARRIVED`: acampamento com base limpa, lanterna/fogueira central, estandarte e caixotes.
  - `REBUILDING_HALL`: **Town Hall** em pedra e madeira (piso, paredes, portal, telhado, lareira e lanternas).
  - `BUILDING_WORKSHOPS`: oficina específica da especialização (fazenda cercada, boca de mina + minério, madeireira, forja com chaminé, tendas de mercado ou praça de ofícios).
  - `ESTABLISHING_WAREHOUSE`: **Armazém** de madeira e pedra com caixotes estocados.
  - `THRIVING_COLONY`: 4 torres/paliçadas de perímetro + 2 casas de colonos iluminadas.
- **NPCs Vivos, Caravanas e Raids (`ColonyEntityManager`):** spawna NPCs nativos via `NPCPlugin.get().spawnNPC(...)` proporcionais à população (limite configurável, padrão `10` por colônia) quando há jogador próximo (`96` blocos), remove automaticamente ao se afastar ou no `shutdown()`, e spawna mercadores de caravana e bandos de invasão em eventos próximos.
- **Painel de UI Nativo (`HyColoniesOverviewPage` + `Common/UI/Custom/Pages/HyColoniesOverview.ui`):** `InteractiveCustomUIPage` aberto via `PageManager` com resumo global, lista de colônias e botões **+1 Dia**, **+5 Dias**, **Fundar Aqui**, **Atualizar** e **Ir** (teleporte direto).
- **Descoberta e Proximidade Automática (`WorldProximityCoordinator`):** monitora a posição dos jogadores online para descobrir novas ruínas/vilas durante a exploração (espaçamento mínimo de `240` blocos), reconciliar visitas, construir estágios desbloqueados e gerenciar NPCs.

## Versionamento

A partir da 0.2.0, o HyColonies segue o versionamento SemVer definido em 30/12/2026. Cada fase do roadmap corresponde a uma versão minor, da 0.2 (Economia Real) à 0.9 (Identidade). Funcionalidades novas abrem uma minor; correções e polimentos aumentam o PATCH. A versão atual, 0.1.17-alpha, ainda não foi instalada; a próxima funcionalidade abre a 0.2.0.

O plano por versão, as 107 funcionalidades e os critérios para lançar a 1.0 estão em [docs/ROADMAP.md](docs/ROADMAP.md). O histórico de mudanças fica no [CHANGELOG.md](CHANGELOG.md).

## Como Compilar

Requer **JDK 25** (OpenJDK 25 / Temurin 25):

```bash
./gradlew test build --no-daemon
```

O JAR final sai em `build/libs/hycolonies-0.1.0-alpha.jar`.

## Passo a Passo para Testar Tudo ao Vivo no Hytale `0.8.x`

1. **Instale o plugin:** copie `hycolonies-0.1.0-alpha.jar` para:
   - **Windows (singleplayer / servidor local):** `%appdata%\Hytale\UserData\Mods\`
   - **Servidor dedicado:** pasta `mods/` do servidor Hytale `0.8.x`.
2. **Entre no mundo** e confirme no log:
   `[HyColonies] Setup complete` e `[HyColonies] Living-world coordinator started`.
3. **Veja uma colônia nascer na sua frente:**
   - Vá para um terreno plano e rode `/hycolonies found Oakvale FARMING` (ou `/hyc found Ironcrag MINING`).
   - O plugin usa suas coordenadas reais `(x, y, z)` e marca a **Prefeitura** e a **Cabana do Construtor** como obras de nível 0, pelas plantas (o mesmo vale para a confirmação no modo Bird-Eye e para o botão **Fundar Aqui**). Um colono vira Construtor e ergue primeiro a Prefeitura, depois a Cabana do Construtor, bloco a bloco. Os colonos aparecem como NPCs nativos. Nenhum bloco procedural é colocado.
   - Vilas nativas descobertas recebem a Prefeitura em obra assim que um jogador chega perto, antes do tick diário.
   - `/hycolonies build <id>` conclui ou melhora os prédios da colônia pelas plantas, como `/hycolonies debugbuild <id> --all`.
4. **Abra o painel visual nativo:**
   - Rode `/hycolonies ui` (ou `/hyc ui`).
   - Teste os botões **+1 Dia**, **+5 Dias**, **Fundar Aqui**, **Atualizar** e **Ir** (teleporte imediato para qualquer colônia).
5. **Explore o mapa para descoberta automática:**
   - Caminhe/voe mais de `240` blocos para longe de qualquer assentamento existente — o `WorldProximityCoordinator` descobre novas ruínas (`30%` selecionadas para revitalização em estágios) e vilas nativas automaticamente e avisa no chat.
   - Use `/hycolonies tp <id>` para visitar qualquer local descoberto e `/hycolonies build <id>` para concluir os prédios pelas plantas.
