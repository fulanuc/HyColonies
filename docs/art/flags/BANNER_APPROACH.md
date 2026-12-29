# Estudo de Referência e Approach de Implementação — Estandartes e Bandeiras do HyColonies

**Autor:** Arteiro · **Data:** 29/12/2026 (horário de Brasília)
**Alvo:** Hytale 0.8.3 · **Pasta de protótipo de arte:** `docs/art/flags/banner_v1/`
**Repositórios open-source estudados:** `/workspace/banner-mods-study/` e `/workspace/hytale-deep-study/minecolonies/`

---

## 1. Levantamento de Mods de Referência (Hytale e Minecraft)

Pesquisamos CurseForge, Modrinth, GitHub e fóruns de modding do Hytale (`r/HytaleModding`, `hytale-docs.com`, `hytale-modding-handbook`), além das referências clássicas do Minecraft. Nenhum código ou asset foi copiado — apenas o **approach técnico** foi analisado.

| Mod / Projeto | Jogo | Hub / Link | Downloads / Nota | Última Atualização | Licença | Approach Técnico |
|---|---|---|---|---|---|---|
| **Web Image Frames** (`ImageFrames-Hytale`) | Hytale 0.8.x | [CurseForge](https://www.curseforge.com/hytale/mods/imageframes) · [GitHub](https://github.com/Jacobwasbeast/ImageFrames-Hytale) | 2.184 downloads | 19/02/2026 | **MIT** | **Runtime AssetPack dinâmico:** registra pack gravável em runtime (`AssetModule.registerPack`), compõe PNG em `BufferedImage`, registra `FileCommonAsset` no `CommonAssetRegistry`, envia ao cliente e carrega `BlockType` JSON sob demanda via `HytaleAssetStore`. Inclui bloco de **Banner** (`image_frames:banner`). |
| **More Banners** | Hytale 0.8 EA | [CurseForge](https://www.curseforge.com/hytale/mods/more-banners) | 10.069 downloads | 14/12/2026 | All Rights Reserved | **Assets estáticos + `State`:** >60 banners em 4 formatos (Wall, Double, Pole, Ceiling); troca cor usando Martelo (estados/variantes pré-definidos no `BlockType`). |
| **Universal Flags** | Hytale EA | [CurseForge](https://www.curseforge.com/hytale/mods/universal-flags) | 2.204 downloads | 05/02/2026 | **MIT** | **Assets estáticos por bandeira:** 1 `BlockType` + 1 textura PNG por nação/casa, com animação `.blockyanim` e bancada `Flag Loom`. |
| **Weaver's Atelier** | Hytale EA | [CurseForge](https://www.curseforge.com/hytale/mods/weavers-atelier) | 745 downloads | 25/01/2026 | All Rights Reserved | **Assets estáticos + bancada `Loom`:** modelos 3D customizados e variantes fixas de estandartes. |
| **GoT Banners** | Hytale EA | [CurseForge](https://www.curseforge.com/hytale/mods/got-banners) | 524 downloads | 22/02/2026 | All Rights Reserved | **Assets estáticos:** 1 textura/bloco por casa heráldica, craft na Furniture Workbench. |
| **Pride Flags & Banners** | Hytale EA | [CurseForge](https://www.curseforge.com/hytale/mods/pride-flags-banners) | 343 downloads | 26/01/2026 | All Rights Reserved | **Assets estáticos:** 12 bandeiras fixas em 2 modelos (parede e mastro com balanço). |
| **Color Dye's** | Hytale EA | [CurseForge](https://www.curseforge.com/hytale/mods/color-dyes) | 189 downloads | 25/01/2026 | **MIT** | Itens de corante estáticos + Color Mixer Workbench (sem tint dinâmico de blocos). |
| **Beautiful Banners** | Hytale EA | [CurseForge](https://www.curseforge.com/hytale/mods/beautiful-banners) | 172 downloads | 10/02/2026 | All Rights Reserved | **Assets estáticos:** texturas pré-geradas na Furniture Workbench. |
| **HyperFactions** | Hytale 0.8.x | [GitHub](https://github.com/HyperSystemsDev/HyperFactions) | Open-source ativo | 2026 | **GPL-3.0** | Cor de facção (`#rrggbb`) aplicada apenas na UI (`.ui`) e mapa de zonas; não possui bloco de estandarte 3D customizável. |
| **Minecraft Vanilla Banners** | Minecraft | Referência de motor | Nativo | — | Proprietário | **Camadas em GPU:** `BannerBlockEntity` salva lista de `(BannerPattern, DyeColor)` em NBT; cliente renderiza empilhando máscaras em escala de cinza com tint de shader/vértice. |
| **MineColonies** | Minecraft | [GitHub](https://github.com/ldtteam/minecolonies) (local em `/workspace/hytale-deep-study/minecolonies`) | Referência principal | 2026 | **GPL-3.0** | `BlockColonyFlagBanner` + `TileEntityColonyFlag` + `TileEntityColonyFlagRenderer`: salva `ListTag` de padrões na colônia, sincroniza via `ColonyFlagChangeMessage` e reutiliza `BannerRenderer` (camadas na GPU). |
| **Field** | Minecraft | [GitHub](https://github.com/Team-Collections/field) | Open-source | 2026 | **MIT** | Estende o pipeline vanilla de camadas via Mixins (remove limite de 6 camadas) + `HangingBannerRenderer`. |
| **Heralds II / AdditionalBanners** | Minecraft | [Modrinth](https://modrinth.com/mod/heralds-ii) · [GitHub](https://github.com/Darkhax-Minecraft/AdditionalBanners) | Referência heráldica | 2025–2026 | LGPL-2.1 / MIT | Adiciona dezenas de máscaras heráldicas ao sistema de camadas vanilla do Minecraft. |

---

## 2. O que o Motor do Hytale 0.8.3 Confirma vs. O que é Incerto

### Confirmado com evidência direta no código e nos assets vanilla

1. **Banners vanilla usam `DrawType: "Model"` + `.blockymodel` + `.blockyanim` + textura 64×128:**
   - Evidência: `/workspace/hytale-assets/vanilla/Server/Item/Items/Furniture/Human/Unique/Furniture_Human_Ruins_Banner.json` e `Common/Blocks/Decorative_Sets/Human_Ruins/Banner.blockymodel` + `Banner_Swing.blockyanim`.
   - O modelo vanilla possui 4 nós: `Beam` (barra horizontal `40×6×6`) e 3 quads encadeados `Cloth` (`32×36`), `Cloth2` (`32×31`), `Cloth3` (`32×27`), somando `32×94` px de pano no UV em `(10, 18)`.
   - A animação `Banner_Swing.blockyanim` anima exatamente os nomes de nó `Cloth`, `Cloth2` e `Cloth3` com rotação suave no eixo X (`±0.0218 rad`). Qualquer `.blockymodel` nosso que preserve essa hierarquia de nomes de nó herda o balanço ao vento de graça.
2. **NÃO existe tint RGB arbitrário por instância de bloco nem shader de camadas no cliente:**
   - Evidência: nos 3.194 blocos vanilla (`/workspace/hytale-assets/vanilla/Server/Item/Items/`), `Tint` / `BiomeTint` existem apenas para vegetação/bioma por chunk (`Plant_Fern.json`, `Plant_Bush.json`), e blocos coloridos como lã (`Cloth_Block_Wool_*`) ou telhados (`Cloth_Roof_Blue.json`) são `BlockType` separados.
3. **SIM, existe AssetPack dinâmico em runtime com envio de textura + `BlockType` ao cliente:**
   - Evidência direta em `/workspace/banner-mods-study/ImageFrames-Hytale/src/main/java/dev/jacobwasbeast/`:
     - `ImageFrameRuntimeManager.java:226` — `AssetModule.get().registerPack(packName, runtimeAssetsPath, manifest, true)` registra um AssetPack mutável em disco durante o servidor rodando.
     - `ImageFrameRuntimeManager.java:577-582` e `1300-1304` — gera PNG em memória via `BufferedImage` + `ImageIO`, grava no pack e registra como `FileCommonAsset` via `CommonAssetRegistry.addCommonAsset(pack, asset)`.
     - `CommonAssetUtil.java:78-115` — invalida o cache e envia aos jogadores conectados via `CommonAssetModule.get().sendAsset(asset, false)` (ou batch + `RequestCommonAssetsRebuild`).
     - `ImageFrameRuntimeManager.java:1306-1318` — grava JSON de `BlockType` em `Server/Item/Block/Blocks/...` apontando para `CustomModel` e `CustomModelTexture` e carrega em runtime com `HytaleAssetStore.loadAssetsFromPaths(pack, paths, updateQuery, true)`.
     - `ImageFrameRuntimeManager.java:1160-1168` — faz broadcast do novo `BlockType` aos clientes com `assetStore.getPacketGenerator().generateUpdatePacket(...)` + `Universe.get().broadcastPacketNoCache(packet)`.
     - **Atenção à ordem obrigatória:** o `ImageFrames` valida `CommonAssetRegistry.hasCommonAsset(assetPath)` e envia as texturas **antes** de registrar/enviar o `BlockType` (linhas 412 e 1147), evitando textura rosa/quebrada no cliente.

### Pontos incertos (validar no teste prático no Odyssey)

1. **Hot-reload da textura quando uma colônia muda a bandeira já colocada:**
   - Trocar o bloco para um novo `BlockType` (`HyColonies_Banner_<novo_pattern>_<nova_pri>_<nova_sec>`) é mais seguro do que sobrescrever um PNG existente com o mesmo nome, porque evita cache antigo no cliente e permite que outras colônias mantenham a chave anterior.
2. **Limite prático de `BlockType` dinâmicos e comportamento em reconexão de jogador:**
   - Como no HyColonies cada colônia ativa gera **apenas 1 chave única** (ex.: 1 a 20 `BlockType` num servidor inteiro, compartilhados por todos os estandartes da mesma colônia), o volume é mínimo — muito menor que `ImageFrames`, que gera dezenas de tiles por imagem. Ainda assim, vale testar reconexão de cliente após `registerPack` + `loadAssetsFromPaths` no Odyssey.
3. **Preview do emblema na UI (`HyColoniesFlagEditor.ui`):**
   - Ainda precisa confirmar no Odyssey se `Common/UI/...` servido via runtime pack atualiza instantaneamente dentro de uma página `.ui` já aberta ou se exige reabrir a página após `sendAsset`. Como alternativa imediata na UI, o editor pode mostrar a paleta de cores + ícones estáticos das 16 máscaras (ou swatch composto) sem depender de reload durante o clique.

---

## 3. Comparação dos Approaches

| Critério | A. Estático pré-gerado (16×16×16) | B. `State` / Variantes no `BlockType` | C. Camadas em Shader (estilo Minecraft) | D. **Runtime AssetPack sob demanda (Recomendado)** |
|---|---|---|---|---|
| **Combinações suportadas** | 4.096 JSONs + 4.096 PNGs no JAR (inviável) | Limitado a poucas cores (ex.: 16 sem emblema) | Infinitas | **Todas as 4.096** (e expansível p/ camadas futuras) |
| **Tamanho do JAR** | ~30–50 MB só de bandeiras | Pequeno (~1 MB) | Pequeno | **Minúsculo (< 150 KB):** 1 modelo + 1 base + 1 shade + 16 máscaras |
| **Viável no Hytale 0.8.3?** | Sim, mas explode memória/boot | Só para 1 cor (sem 2ª cor + padrão) | **Não** (motor não expõe shader custom de bloco) | **Sim — comprovado em produção** (`ImageFrames-Hytale`) |
| **Animação de vento** | Sim | Sim | Sim | **Sim** (`Banner_Swing.blockyanim` nativo) |
| **Desempenho / Rede** | Alto custo no boot | Bom | Ótimo | **Ótimo:** gera 1 PNG (~3 KB) + 1 JSON só quando a colônia escolhe/muda a bandeira; todos os postes da colônia compartilham o mesmo `BlockType` |
| **Complexidade de código** | Baixa | Baixa | Impossível hoje | Média (já mapeada via `ImageFrames`) |

---

## 4. Recomendação Oficial para o HyColonies

**Adotar o Approach D (Runtime AssetPack sob demanda) como sistema principal, com um Fallback Estático de 16 cores (1 bloco simples por `ColonyColor`) caso o runtime pack falhe ou seja desativado por config.**

### Arquitetura recomendada

1. **Chave canônica (deduplicada entre colônias e prédios):**
   - `HyColonies_Banner_<pattern>_<primary>_<secondary>`
     Exemplo: `HyColonies_Banner_tower_blue_yellow`.
   - Todos os estandartes da mesma colônia (Prefeitura, Postos de Guarda, etc.) — e até de outra colônia que escolha a mesma combinação — apontam para o **mesmo único `BlockType` e a mesma única textura PNG**.
2. **Pipeline de composição server-side (64×128 RGBA em `BufferedImage`):**
   - Entrada estática do JAR:
     - `banner_base_64x128.png` (mastro de madeira, base, barra horizontal, pontas douradas e silhueta do pano).
     - `banner_shade_64x128.png` (mapa multiplicativo de dobras/sombreamento do tecido).
     - `masks_16/emblem_<pattern>_32.png` (16 máscaras oficiais alinhadas a `EmblemPattern.java`, usando as cores-chave `#FF0000`, `#00FF00`, `#0000FF`, `#00FFFF`, `#2A1A10`).
   - Algoritmo determinístico (~1 ms em CPU):
     1. Clona `banner_base_64x128.png`.
     2. Preenche a região do pano (`x = 10..41, y = 18..111`, `32×94` px, com cauda chanfrada na base) com `primary`, adicionando barra/franja decorativa superior e inferior em `secondary`.
     3. Centraliza a máscara `32×32` tingida (substituindo `#FF0000 -> primary`, `#00FF00 -> secondary`, `#0000FF -> darken(primary, 0.74)`, `#00FFFF -> darken(secondary, 0.74)`, mantendo `#2A1A10` fixo) na região nobre do pano (`x = 10..41, y = 34..65`, sobre os nós `Cloth` e `Cloth2`).
     4. Multiplica o RGB da região do pano por `banner_shade_64x128.png` (preservando alpha binário e nitidez do contorno) para integrar dobras de tecido no estilo pintado à mão do Hytale.
     5. Salva como PNG em `<runtimePack>/Common/Blocks/HyColonies/Banners/runtime/<key>.png`.
3. **Sincronização e Persistência:**
   - **Persistência no mundo:** a colônia continua salvando apenas `ColonyFlag(pattern, primary, secondary)` no JSON da colônia (como já faz hoje em `ColonyFlag.java`). O cache em disco do runtime pack é reconstruído automaticamente no `start()` a partir das colônias carregadas (sem sujar o save do mundo).
   - **Ao mudar a bandeira na UI / comando:** gera a nova chave se não existir no cache -> registra `FileCommonAsset` + `sendAsset` -> carrega `BlockType` + `broadcastPacketNoCache` -> atualiza os blocos nos `BannerSpot` da colônia via `ColonyBannerService`.
4. **Limpeza de cache:**
   - Cada combinação gera apenas ~3 KB (PNG) + ~1 KB (JSON). O cache mantém todas as chaves usadas na sessão e faz limpeza apenas no reinício do servidor (reconstruindo só as bandeiras das colônias existentes).

---

## 5. Divisão Clara de Trabalho: Arte vs. Código (Java)

### Parte da Arte (Arteiro) — já prototipada em `docs/art/flags/banner_v1/`

1. **Modelo 3D próprio:** `ColonyBanner.blockymodel` (1×2 blocos, mastro vertical central + base + barra horizontal com remates dourados + pano em 3 segmentos `Cloth`, `Cloth2`, `Cloth3` compatíveis com `Banner_Swing.blockyanim`).
2. **Textura-base 64×128:** `banner_base_64x128.png` (mastro, base, barra e ferragens pintados no estilo Hytale + recorte de cauda do pano).
3. **Mapa de sombreamento 64×128:** `banner_shade_64x128.png` (dobras verticais/horizontais do tecido para multiplicação).
4. **Todas as 16 máscaras 32×32** em `banner_v1/masks_16/`, cobrindo 100% do `EmblemPattern.java` (incluindo os 4 padrões novos: `plain`, `circle`, `triangle`, `crescent`).
5. **Template de `BlockType` JSON:** `banner_blocktype_example.json` com `CustomModel`, `CustomModelAnimation`, `CustomModelTexture`, `HitboxType: "Banner"` e `VariantRotation: "NESW"`.
6. **Após validação do bot principal:** copiar os assets aprovados para `src/main/resources/Common/Blocks/HyColonies/Banners/` (e gerar o fallback estático de 16 cores se necessário).

### Parte do Código (Bot Principal — Java)

1. **`ColonyBannerRuntimePack.java`** (inspirado no approach do `ImageFrames-Hytale`, escrito do zero):
   - Registrar o pack `HyColoniesRuntimeBanners` em `<dataDir>/hycolonies_runtime_banners/` via `AssetModule.get().registerPack(packName, path, manifest, true)` durante o `start()`.
   - No boot, varrer todas as colônias registradas e pré-gerar suas chaves ativas antes dos jogadores entrarem.
2. **`ColonyBannerTextureComposer.java`:**
   - Implementar o compositor `BufferedImage` (64×128) usando `banner_base_64x128.png`, `banner_shade_64x128.png` e `masks_16/emblem_<id>_32.png` conforme o contrato da seção 4.
   - Retornar `byte[]` PNG e salvar em `Common/Blocks/HyColonies/Banners/runtime/<key>.png`.
3. **Registro dinâmico de `CommonAsset` + `BlockType`:**
   - Registrar `FileCommonAsset` no `CommonAssetRegistry` e enviar via `CommonAssetModule.get().sendAsset(...)` **antes** do `BlockType`.
   - Gerar `Server/Item/Block/Blocks/HyColoniesBanners/<key>.json` a partir do template `banner_blocktype_example.json`, carregar com `HytaleAssetStore.loadAssetsFromPaths(...)` e enviar via `generateUpdatePacket` + `Universe.get().broadcastPacketNoCache(...)`.
4. **Atualizar `ColonyBannerService.java`:**
   - Trocar `Furniture_Human_Ruins_Banner` + bloco de lã ao lado pelo `BlockType` dinâmico `HyColonies_Banner_<pattern>_<primary>_<secondary>` (com fallback para o comportamento atual caso o runtime pack não esteja disponível).
   - Ao receber alteração em `FlagService` / `FlagSubCommand` / UI do Editor de Bandeira, chamar `ensureBannerBlockType(flag)` e atualizar os `BannerSpot` da colônia.
5. **Teste no Odyssey:**
   - Validar em jogo: (a) criação inicial do banner ao fundar/carregar colônia, (b) troca de padrão/cor ao vivo com jogador conectado, (c) animação `Banner_Swing.blockyanim` funcionando nos nós `Cloth/Cloth2/Cloth3`, (d) reconexão de jogador vendo o banner já colocado.
