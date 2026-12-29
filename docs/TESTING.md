# Testes do HyColonies

Regra da suíte a partir da 0.1.8. O laudo que originou esta poda está em `/workspace/hycolonies-test-audit/LAUDO_TESTES.md`.

## Camadas

Cada teste tem exatamente uma tag do JUnit 5: `fast`, `content` ou `slow`.

| Camada | Task | Tag | O que entra | Quando rodar |
|---|---|---|---|---|
| Núcleo rápido | `./gradlew testFast` | `fast` | Regras de domínio, moradia, permissões puras, logística, fazenda, RPG, persistência e regressões que não leem assets | Durante a iteração de código |
| Contrato de conteúdo | `./gradlew testContent` | `content` | Arquivos `.ui`, catálogo vanilla 0.8.3, plantas (telhados, móveis, camas, altura) e bandeira (texturas, modelo, paleta) | Quando o Arteiro entrega `.ui`, plantas, PNGs ou modelo |
| Simulação longa | `./gradlew testSlow` | `slow` | Só o que é lento de verdade: hoje os 3 testes longos do `NpcGrowthGovernorTest` | Antes de instalar no Odyssey e antes de subir ao GitHub, junto com a suíte completa |
| Suíte completa | `./gradlew test` | todas | As três camadas | Gate obrigatório antes de instalar no Odyssey e antes de publicar |

Use `--max-workers=1`.

Fora da camada `slow`, o orçamento é 0,5 s, mas isso não é um timeout que reprova: numa máquina lenta o teste pode passar de 0,5 s e continuar válido. O timeout global em `src/test/resources/junit-platform.properties` é de segurança, `junit.jupiter.execution.timeout.default = 5 s`, só para pegar travamento. No fim de `test`, `testFast` e `testContent`, os testes acima de 0,5 s são impressos como aviso. `./gradlew testBudget` reprova se algum desses testes passou de 0,5 s, e só roda quando for chamado de propósito.

A simulação de 30 dias do mundo vivo fica em `fast`: ela roda bem abaixo de 0,5 s. O teste concorrente do registro também fica em `fast`, com cerca de 200 iterações.

## O que não entra num teste novo

- Contagem exata de fixtures ou assets que crescem a cada versão (número de plantas, de móveis, de linhas do catálogo).
- ID literal escolhido pela arte, quando o contrato útil é "o bloco existe no catálogo vanilla".
- Texto exato de chat ou de log em português. Valide categoria, contagem ou dado.
- Grep de código-fonte `.java` para guardar um estado transitório.
- Placeholder temporário e migração de build que nunca chegou ao mundo.

## Quando adicionar ou podar

- Adicione um teste ao corrigir um bug real ou ao introduzir comportamento de domínio ou contrato de asset.
- Se um comportamento for substituído ou removido, apague ou atualize o teste antigo na mesma mudança.
- Não deixe teste de estado transitório nem de código morto.

## Lacunas conhecidas (ainda sem teste)

Não foram criados testes novos para estas lacunas. Cobrir quando a área for mexida:

1. Permissões em runtime (`hytale/permission`): a ligação com os eventos de quebrar bloco, usar bloco e dano. `PermissionService` já tem teste da lógica pura.
2. Binding das telas em `hytale/ui`: `BuildingListPage`, `BuildingInspectorPage`, `ColonistListPage`, `ColonistInspectorPage`, `WarehousePage`, `EventLogPage`, `CityCaneMenuPage` e `ColonyMapPage`.
3. Sono físico e placa: `BedSleepController` (colono deitar na cama, inclusive no 2º andar) e `HouseNameplateService` (placa por proximidade). A lógica pura de `HousingRegistry` e `BedSleepPlanner` já tem teste.
4. Pontes físicas: `HytalePhysicalBuilderBridge`, `HytaleCourierBridge`, `HytaleFarmerBridge`, `HytaleWarehouseChestBridge`, `NativeColonistWalker` e `NightGatheringController`, incluindo a drenagem de água da `FluidSection`.
5. Ameaças e diplomacia: `ThreatEventRecord`, `ThreatType`, `DiplomacyManager` e `ColonyEconomyState`, hoje só exercitados de forma indireta.
6. Proteção da área reservada contra blocos do jogador: `ReservedAreaPlaceBlockSystem` e `BirdEyeCombatDamageSystem`.
