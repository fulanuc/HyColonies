# Formatos de assets do Hytale 0.8.3 — guia para o HyColonies

Autor: Arteiro · Data: 29/12/2026 (horário de Brasília)

## Como ler este guia

Cada afirmação leva uma marca:

- **[ARQUIVO]** — confirmado por arquivo real que está no box (asset de mod público, recurso do próprio HyColonies ou log do servidor 0.8.3).
- **[DOC]** — vem de documentação de modding da comunidade (não oficial). Pode estar desatualizada em relação ao 0.8.3.
- **[INFERIDO]** — dedução minha a partir dos arquivos/documentação; precisa ser confirmado no jogo ou no `Assets.zip`.

**Limite importante:** o `Assets.zip` do jogo (vanilla) **não está no box**. Procurei por `Assets.zip`, `*.blockymodel`, `*.blockyanim` e `CommonAssetsIndex*` no box inteiro. Não há extração do vanilla. O que existe são assets de **mods públicos**, que seguem o mesmo formato e apontam para caminhos vanilla (ex.: `Items/Weapons/Staff/Wood.blockymodel`, `Characters/Player.blockymodel`). Por isso, os caminhos vanilla citados aqui são **referenciados** por mods/pelo HyColonies, mas o conteúdo vanilla em si não foi aberto.

Fontes locais usadas:

| Fonte | O que tem |
|---|---|
| `/workspace/hycolonies/src/main/resources` | Recursos do próprio mod: `manifest.json`, 4 itens City Cane, role `HyColonies_Colonist`, 8 arquivos `.ui`, 3 PNG de barra, 14 blueprints |
| `/workspace/hycolonies-npc-study/mods/SimTale` | 742 `.blockymodel`, cosméticos (`Common/Cosmetics/*`), modelos de NPC (`Server/Models`), blocos com modelo (`Common/Blocks/SimTale`), hitboxes, ícones 64×64 |
| `/workspace/hycolonies-npc-study/mods/AlecsTamework` | Itens com modelo, `.blockyanim`, UI com `PatchStyle`/`Border` (9-slice) |
| `/workspace/hycolonies-npc-study/mods/BOs-Cats-Companion` | Bloco-móvel com `CustomModel`, `IconProperties`, `Icons/ModelsGenerated` |
| `/workspace/hycolonies-npc-study/mods/Hytale-NPC-Portfolio` | Modelos de NPC de profissão (Builder, LumberyardNPC, Storekeeper...) baseados em `Characters/Player.blockymodel` + cosméticos |
| `/workspace/hytale-deep-study/extract/{mmo,rpg}` | JARs de mods 0.8 extraídos: ícones `Icons/ItemsGenerated`, UI |
| `/workspace/hycolonies-npc-study/mods/SimTale/wiki/static/img` | Ícones 64×64 de itens/móveis vanilla (inclui móveis Kweebec) — usados só como referência de estilo |
| `/workspace/hycolonies-t84/console-run1.log` | Log do servidor 0.8.3 carregando o HyColonies |
| `/workspace/aetherhaven-ref` | Todos os Direitos Reservados: olhei só tamanhos de imagem e estrutura de pastas, nada foi copiado |

Fontes web (comunidade):

- Doctale — Blockbench Setup: https://doctale.dev/tutorials/blockbench/setup/
- Doctale — Item System Overview: https://doctale.dev/asset-development/items/overview/
- Doctale — NPC Model Definitions: https://doctale.dev/asset-development/npcs/models/
- Doctale — NPC Attachments: https://doctale.dev/asset-development/npcs/attachments/
- Hytale Modding Handbook — UI System (diz "Verified against 0.7.2"): https://github.com/inkthorne/hytale-modding-handbook/blob/main/docs/ui.md
- HytaleCharts — Asset Editor & Blockbench guide: https://hytalecharts.com/news/hytale-asset-editor-blockbench-custom-models-guide
- Myrlin — guias de `.blockymodel` (baseados no plugin Hytale Models 0.11.0, conferidos contra 0.7.2): https://myrlin.io/docs/hytale

---

## 1. Onde cada coisa fica no pacote de assets do mod

O mod declara `"IncludesAssetPack": true` no `manifest.json` **[ARQUIVO]** (`/workspace/hycolonies/src/main/resources/manifest.json`, `ServerVersion: ">=0.8.0 <0.9.0"`). O log do 0.8.3 confirma: `Loaded pack: HyColonies:HyColonies from hycolonies-0.1.0-alpha.jar` **[ARQUIVO]**.

Tudo vai em `src/main/resources/`, dividido em duas raízes:

```
src/main/resources/
├── manifest.json
├── Common/                         ← assets "de cliente": modelos, texturas, ícones, UI, sons
│   ├── Items/<Mod>/<Item>/X.blockymodel + X_Texture.png      (modelos de item)
│   ├── Blocks/<Mod>/X.blockymodel + X_Texture.png            (modelos de bloco/móvel)
│   ├── BlockTextures/X.png                                   (textura de bloco cubo 32×32)
│   ├── Resources/<Item>/...                                  (modelos de item usados por alguns mods)
│   ├── NPC/<...>/                                            (modelos/animações de NPC)
│   ├── Characters/Animations/... .blockyanim                 (animações)
│   ├── Cosmetics/<Slot>/...                                  (roupas/chapéus/capas)
│   ├── Icons/ItemsGenerated/X.png                            (ícone de item/bloco, 64×64)
│   ├── Icons/Items/X.png                                     (ícone de item, 64×64 — usado pelo SimTale)
│   ├── Icons/ModelsGenerated/X.png                           (ícone de modelo/NPC, 128×128)
│   └── UI/Custom/Pages/*.ui + *.png                          (telas e texturas de UI)
└── Server/                         ← definições "de servidor": JSON de item, bloco, modelo de NPC, role, idioma
    ├── Item/Items/<Mod>/X.json
    ├── Item/Block/Hitboxes/<...>/X.json
    ├── Models/<...>/X.json                                   (aparência de NPC)
    ├── NPC/Roles/<Mod>/X.json
    └── Languages/<locale>/<mod>.lang  (e server.lang em alguns mods)
```

**[ARQUIVO]** Todas essas pastas aparecem nos mods citados. O HyColonies hoje usa só: `Server/Item/Items/HyColonies/`, `Server/NPC/Roles/HyColonies/`, `Server/Languages/en-US/hycolonies.lang`, `Server/HyColonies/Blueprints/` (dados próprios do mod) e `Common/UI/Custom/Pages/`.

Regras de caminho **[ARQUIVO]** (vistas nos JSON):

- Caminhos dentro de JSON **não** levam o prefixo `Common/` nem `Server/`. Ex.: `"Model": "Resources/TownBell/TownBell.blockymodel"` resolve para `Common/Resources/TownBell/...`; `"Icon": "Icons/Items/TownBell.png"` resolve para `Common/Icons/Items/...`.
- Em `.ui`, o caminho de uma página é relativo a `Common/UI/Custom/`. O código do HyColonies usa `"Pages/HyColoniesOverview.ui"` **[ARQUIVO]**.
- Em `.ui`, texturas (`Background`, `BarTexturePath`) são relativas à pasta do próprio `.ui` (as barras do HyColonies usam `"HyColoniesBarBg.png"` ao lado do `.ui`) **[ARQUIVO]**.
- `$C = "../Common.ui"` importa o `Common.ui` do jogo (botões padrão `@TextButton`) **[ARQUIVO]** (uso no HyColonies e em mods; o arquivo vanilla não foi aberto).

---

## 2. Modelos 3D (`.blockymodel`, Blockbench)

### 2.1 Ferramenta

- Blockbench + plugin **Hytale Model** (File > Plugins > "Hytale"). Exporta `.blockymodel` e `.blockyanim`; a textura PNG é exportada à parte. **[DOC]** Doctale.
- Só **cubos** e **quads planos**. Máximo **255 nós** por modelo (cubos + grupos + ossos). **[DOC]** Doctale / HytaleCharts.
- Esticar geometria (`stretch`) só entre **0,7× e 1,3×** para não deformar o pixel. **[DOC]**

### 2.2 Estrutura do arquivo

**[ARQUIVO]** Exemplo real (trecho de `SimTale .../Common/Resources/TownBell/TownBell.blockymodel`):

```json
{
  "nodes": [
    {
      "id": "1",
      "name": "R-Attachment",
      "position": {"x": -0.44444, "y": 1, "z": 0},
      "orientation": {"x": 0, "y": 0, "z": 0, "w": 1},
      "shape": {"type": "none", "offset": {"x": 0, "y": 0, "z": 0},
                "stretch": {"x": 1, "y": 1, "z": 1},
                "settings": {"isPiece": true}, "textureLayout": {},
                "unwrapMode": "custom", "visible": true,
                "doubleSided": false, "shadingMode": "flat"},
      "children": [
        {
          "id": "2", "name": "base",
          "position": {"x": 0.44444, "y": 1, "z": 0},
          "orientation": {"x": 0, "y": 0, "z": 0, "w": 1},
          "shape": {
            "type": "box",
            "offset": {"x": 0, "y": 0, "z": 0},
            "stretch": {"x": 1, "y": 1, "z": 1},
            "settings": {"isPiece": false, "size": {"x": 16, "y": 2, "z": 8}},
            "textureLayout": {
              "front":  {"offset": {"x": 0,  "y": 2}, "mirror": {"x": false, "y": false}, "angle": 0},
              "back":   {"offset": {"x": 16, "y": 2}, "mirror": {"x": false, "y": false}, "angle": 0},
              "left":   {"offset": {"x": 32, "y": 2}, "mirror": {"x": false, "y": false}, "angle": 0},
              "right":  {"offset": {"x": 40, "y": 2}, "mirror": {"x": false, "y": false}, "angle": 0},
              "top":    {"offset": {"x": 0,  "y": 4}, "mirror": {"x": false, "y": false}, "angle": 0},
              "bottom": {"offset": {"x": 16, "y": 4}, "mirror": {"x": false, "y": false}, "angle": 0}
            },
            "unwrapMode": "custom", "visible": true,
            "doubleSided": false, "shadingMode": "standard"
          }
        }
      ]
    }
  ],
  "format": "character",
  "lod": "auto"
}
```

Pontos observados **[ARQUIVO]**:

- Raiz: `nodes` (árvore), `lod: "auto"`, e às vezes `format: "character"` (TownBell, Bathtub, Nametag). Capas (`Cape_Basic.blockymodel`) e `Player_Child.blockymodel` **não** têm `format`. **[INFERIDO]** `format` é opcional.
- `shape.type`: `none` (grupo/osso), `box` (cubo), `quad` (plano, visto em capas, com `settings.normal` como `"+Z"`/`"-Z"` e `doubleSided: true`).
- `orientation` é um quaternion `{x, y, z, w}`.
- `textureLayout.<face>.offset` é o canto da face na textura, em pixels.
- `shadingMode`: `standard` nos cubos, `flat` em grupos e quads de capa.
- Itens segurados têm um nó raiz chamado `R-Attachment` (ponto de encaixe na mão). **[ARQUIVO]** TownBell. Capas têm raiz `Chest` (osso do peito). **[ARQUIVO]**

### 2.3 Escala e densidade de pixel

- **Unidade do modelo:** 32 unidades = 1 bloco. **[INFERIDO, forte]** A banheira do SimTale tem cubos de 32 × 63 unidades e hitbox de ~0,84 × 1,84 blocos (`Server/Item/Block/Hitboxes/Furniture/SimTale_Bathtub.json`), ou seja, ~1 × 2 blocos. O sino (TownBell) vai de y=1 a y≈66 (~2 blocos).
- **Densidade de textura:** props/blocos = **32 px por bloco**; personagens/NPCs = **64 px por bloco**. **[DOC]** Doctale e HytaleCharts. Na prática, 1 unidade de modelo = 1 pixel de textura nos props.
- **Tamanho de textura:** múltiplos de 32 px (32, 64, 96, 128, 256...). **[DOC]** Um guia diz "não quadradas", mas isso é **falso na prática**: há muitas texturas quadradas 32×32, 64×64, 128×128 nos mods **[ARQUIVO]**.
- Tamanhos reais de textura **[ARQUIVO]**: itens 32×32 a 256×256 (maioria 64×64); textura de bloco cubo 32×32; móveis com modelo 64×64 até 512×448; cosméticos 32×32 a 128×128.

### 2.4 Estilo de pintura

A equipe de arte do Hytale pinta sombra, oclusão e luz direto na textura ("iluminação pintada"), em vez de PBR. **[DOC]** HytaleCharts. Os modos de sombra (`shadingMode`) são por nó. **[DOC]**

---

## 3. Texturas

| Uso | Pasta | Tamanho típico | Marca |
|---|---|---|---|
| Textura de bloco cubo | `Common/BlockTextures/` | 32×32 | [ARQUIVO] (SimTale `green_block_preview.png` 32×32; Aetherhaven 20 arquivos 32×32) |
| Textura de modelo de bloco/móvel | `Common/Blocks/<Mod>/` | 64×64 a 512×448 | [ARQUIVO] |
| Textura de modelo de item | `Common/Items/...` ou `Common/Resources/...` | 32×32 a 512×512 | [ARQUIVO] |
| Cosmético | `Common/Cosmetics/<Slot>/` | 32×32 a 128×128; muitos `*_Greyscale.png` | [ARQUIVO] |
| Ícone de item | `Common/Icons/ItemsGenerated/` ou `Common/Icons/Items/` | 64×64 | [ARQUIVO] |
| Ícone de modelo/NPC | `Common/Icons/ModelsGenerated/` | 128×128 | [ARQUIVO] |

Texturas de cosmético em tons de cinza (`*_Greyscale.png`) são coloridas em tempo real por `GradientSet` + `GradientId` (ex.: `"GradientSet": "Hair", "GradientId": "Bubblegum"`). **[ARQUIVO]** (SimTale `Server/Models/Generated/SimTale_Human_Male_32.json`) e **[DOC]** Doctale Attachments.

---

## 4. Animações (`.blockyanim`)

**[ARQUIVO]** Exemplo real (trecho de `AlecsTamework .../Common/Characters/Animations/Items/Dual_Handed/Tw_Dart_Rifle/Shoot.blockyanim`):

```json
{
  "formatVersion": 1,
  "duration": 20,
  "holdLastKeyframe": false,
  "nodeAnimations": {
    "Chest": {
      "position": [],
      "orientation": [
        {"time": 0, "delta": {"x": 0, "y": -0.087156, "z": 0, "w": 0.996195}, "interpolationType": "smooth"},
        {"time": 3, "delta": {"x": 0, "y": -0.130526, "z": 0, "w": 0.991445}, "interpolationType": "smooth"}
      ],
      "shapeStretch": [],
      "shapeVisible": [],
      "shapeUvOffset": []
    }
  }
}
```

- As animações são por **nome de nó/osso** (`Chest`, `R-Hand`, `Head`...). Para animar um item segurado, o modelo precisa ter os ossos do rig do jogador. **[INFERIDO]**
- Modelos de NPC listam animações em `AnimationSets` dentro de `Server/Models/*.json`, por estado (`Idle`, `Walk`, `Run`, e estados próprios como `HammerWork`). **[ARQUIVO]** (NPC-Portfolio `Builder.json`) **[DOC]** Doctale.
- O log do 0.8.3 mostra avisos como `Animation Alerted does not exist for model Kweebec_Rootling!` **[ARQUIVO]** — ou seja, um modelo sem certa animação só gera aviso, não quebra.
- Para o HyColonies: as City Canes usam `"PlayerAnimationsId": "Staff"` (animações vanilla de cajado) **[ARQUIVO]**. Um modelo novo de City Cane deve manter o mesmo ponto de pega (`R-Attachment`) e proporção do cajado para reaproveitar `Staff` **[INFERIDO]**.

---

## 5. Itens e ícones de item

### 5.1 Definição do item

**[ARQUIVO]** City Cane T1 do HyColonies (`Server/Item/Items/HyColonies/HyColonies_City_Cane_T1.json`), resumido:

```json
{
  "TranslationProperties": {
    "Name": "hycolonies.items.HyColonies_City_Cane_T1.name",
    "Description": "hycolonies.items.HyColonies_City_Cane_T1.description"
  },
  "Categories": ["Items.Tools"],
  "Quality": "Common",
  "ItemLevel": 10,
  "MaxStack": 1,
  "Icon": "Icons/ItemsGenerated/Weapon_Staff_Wood.png",
  "Model": "Items/Weapons/Staff/Wood.blockymodel",
  "Texture": "Items/Weapons/Staff/Wood_default.png",
  "PlayerAnimationsId": "Staff"
}
```

Hoje as 4 City Canes usam **o mesmo modelo, a mesma textura e o mesmo ícone vanilla de cajado de madeira**. Só mudam `Quality` (Common → Uncommon → Rare → Epic) e `ItemLevel` (10/20/30/40). **[ARQUIVO]**

Campos úteis **[DOC]** Doctale Items: `Parent`, `Scale`, `IconProperties {Scale, Translation[x,y], Rotation[x,y,z]}`, `Light`, `Particles`.

### 5.2 Ícones

- Ícones de item são **PNG 64×64 RGBA** na grande maioria **[ARQUIVO]**: SimTale 18/19 em 64×64; mods extraídos 20/20; Aetherhaven 562/572.
- Ícones de modelo/NPC (`Icons/ModelsGenerated`) são **128×128** **[ARQUIVO]** e são referenciados por `"Icon"` em `Server/Models/*.json` **[ARQUIVO]**.
- O nome da pasta `ItemsGenerated` e o campo `IconProperties` (escala/rotação/translação da câmera) indicam que o jogo **gera** ícones renderizando o modelo em vista isométrica. Rotação comum: `[22.5, 45, 22.5]` **[ARQUIVO]** (HouseBlueprint, Cat_Bed). **[INFERIDO]** Se um mod entrega o PNG em `Icons/ItemsGenerated/`, ele é usado como está; não sei se o 0.8.3 gera ícone sozinho quando falta.
- Visual dos ícones vanilla (referência de estilo): render 3D isométrico do objeto, luz vindo de cima-esquerda, sombra pintada, contorno escuro suave, fundo transparente **[ARQUIVO]** (ícones da wiki do SimTale: bancada, baús/mesa/lanterna Kweebec).

Exemplo mínimo de item próprio do HyColonies (proposta, ainda não criada):

```json
{
  "TranslationProperties": { "Name": "hycolonies.items.HyColonies_City_Cane_T1.name" },
  "Icon": "Icons/ItemsGenerated/HyColonies_City_Cane_T1.png",
  "Model": "Items/HyColonies/CityCane/CityCane_T1.blockymodel",
  "Texture": "Items/HyColonies/CityCane/CityCane_T1_Texture.png",
  "PlayerAnimationsId": "Staff",
  "MaxStack": 1
}
```

Arquivos correspondentes: `Common/Icons/ItemsGenerated/HyColonies_City_Cane_T1.png` (64×64), `Common/Items/HyColonies/CityCane/CityCane_T1.blockymodel`, `Common/Items/HyColonies/CityCane/CityCane_T1_Texture.png`.

---

## 6. Blocos customizados e móveis

Um bloco é um **item** com o objeto `BlockType`. **[ARQUIVO]**

### 6.1 Bloco cubo

**[ARQUIVO]** `SimTale .../Server/Item/Items/Green_Block_Preview.json`:

```json
{
  "TranslationProperties": { "Name": "Green Preview Block" },
  "Categories": ["Blocks.Building"],
  "BlockType": {
    "DrawType": "Cube",
    "Textures": [ { "All": "BlockTextures/green_block_preview.png" } ],
    "Material": "Empty"
  },
  "MaxStack": 100
}
```

### 6.2 Bloco com modelo próprio (móvel)

**[ARQUIVO]** Resumo de `SimTale_Bathtub.json` e `Cat_Bed.json`:

```json
{
  "Icon": "Icons/ItemsGenerated/HyColonies_Builder_Bench.png",
  "Categories": ["Furniture.Benches"],
  "BlockType": {
    "DrawType": "Model",
    "CustomModel": "Blocks/HyColonies/BuilderBench/BuilderBench.blockymodel",
    "CustomModelTexture": [ { "Texture": "Blocks/HyColonies/BuilderBench/BuilderBench_Texture.png", "Weight": 1 } ],
    "HitboxType": "HyColonies_BuilderBench",
    "VariantRotation": "NESW",
    "Material": "Solid",
    "Opacity": "Transparent",
    "Support": { "Down": [ { "FaceType": "Full" } ] },
    "Gathering": { "Breaking": { "GatherType": "Woods" } },
    "BlockParticleSetId": "Wood",
    "BlockSoundSetId": "Wood"
  },
  "PlayerAnimationsId": "Block"
}
```

- `HitboxType` aponta para `Server/Item/Block/Hitboxes/.../<Nome>.json` com uma lista `Boxes` de `{Min, Max}` em frações de bloco; pode passar de 1 bloco (banheira vai até Z=1,92) **[ARQUIVO]**.
- `VariantRotation: "NESW"` permite girar o móvel em 4 direções **[ARQUIVO]**.
- Blocos podem abrir UI ao usar (`Interactions.Use` → `OpenCustomUI`) e ter `BlockEntity` **[ARQUIVO]** (Cat_Bed). Isso serve para a bancada do construtor e para a placa de prédio.
- `CustomModelTexture` aceita lista com `Weight` (variações aleatórias de textura) **[ARQUIVO]**.

---

## 7. Aparência de NPC (colonos)

### 7.1 Cadeia

```
Server/NPC/Roles/<...>/Role.json   "Appearance": "<IdDoModelo>"
        ↓
Server/Models/<...>/<IdDoModelo>.json   Model + Texture + DefaultAttachments + RandomAttachmentSets + AnimationSets
        ↓
Common/NPC/... ou Common/Characters/... .blockymodel + .png
```

**[ARQUIVO]** O role `HyColonies_Colonist` usa `"Appearance": "Kweebec_Rootling"`. Ou seja, hoje todo colono é um Kweebec Rootling, sem diferença por profissão.

**[ARQUIVO]** O modelo de NPC é um JSON em `Server/Models/`. Exemplo real resumido (SimTale, humano com cosméticos):

```json
{
  "Parent": "SimTale_Human_Male",
  "Model": "Characters/Player.blockymodel",
  "GradientSet": "Skin",
  "GradientId": "16",
  "DefaultAttachments": [
    { "Model": "Cosmetics/Overtops/Overtops_Top.blockymodel",
      "Texture": "Cosmetics/Overtops/Overtops_Top_Textures/Long_Leather_Vest_Greyscale.png",
      "GradientSet": "Faded_Leather", "GradientId": "Grey" },
    { "Model": "Cosmetics/Pants/Short_Dungarees.blockymodel",
      "Texture": "Cosmetics/Pants/Short_Dungarees_Textures/Short_Dungarees_Greyscale.png",
      "GradientSet": "Jean_Generic", "GradientId": "Turquoise_Dark" }
  ]
}
```

- `Parent` herda de outro modelo **[ARQUIVO]**.
- `DefaultAttachments` = peças sempre aplicadas; `RandomAttachmentSets` = sorteio com peso por "slot" (ex.: cabelo, olhos) **[ARQUIVO]** / **[DOC]**.
- Campos de modelo: `HitBox`, `EyeHeight`, `MinScale`/`MaxScale`, `AnimationSets` **[ARQUIVO]** (NPC-Portfolio `Builder.json`) **[DOC]**.
- Comportamentos podem trocar anexos em tempo real (`ActionModelAttachment`) **[DOC]** Doctale.

### 7.2 Humanos com cosméticos nativos

O NPC-Portfolio define NPCs de profissão (Builder, LumberyardNPC, Storekeeper, Blacksmith, Miller...) usando `Characters/Player.blockymodel` + peças de `Cosmetics/` (chapéu, colete, calça) e `HotbarItems` no role (ex.: `Tool_Hammer_Iron` para o construtor) **[ARQUIVO]**. Isso mostra que dá para diferenciar profissão por roupa + ferramenta na mão, sem modelo novo.

### 7.3 Kweebecs

- Não há modelo de Kweebec no box. Só referências: roles `Kweebec_Rootling`, `Kweebec_Sproutling`, `Kweebec_Elder`, `Kweebec_Merchant` no código do HyColonies **[ARQUIVO]**, e ícones de móveis Kweebec na wiki do SimTale.
- **[INFERIDO]** Não sei se o modelo do Kweebec aceita os mesmos anexos de cosmético do jogador (chapéu, capa, avental). Os cosméticos são feitos para o rig `Characters/Player.blockymodel`; o rig do Kweebec pode ter ossos e proporções diferentes. **Precisa conferir no `Assets.zip`** (`Server/Models/.../Kweebec_Rootling.json` e o `.blockymodel` dele).
- Alternativas se o Kweebec não aceitar cosméticos: (a) usar colonos humanos (rig do jogador) com roupa por profissão; (b) criar modelos próprios de acessório presos aos ossos do Kweebec; (c) manter o Kweebec e diferenciar só pela ferramenta na mão (`HotbarItems`), se o Kweebec segurar itens.

### 7.4 Capas e visitantes

O BLUEPRINT do estudo (`/workspace/hytale-deep-study/BLUEPRINT.md`) propõe usar a capa (`PlayerSkin.cape`, via `CosmeticRegistry`) como pista visual do nível de recrutamento de visitantes. Isso vale para entidades com skin de jogador **[INFERIDO]**; para NPC comum, a capa entra como attachment em `DefaultAttachments` (há `Cosmetics/Capes/Cape_*.blockymodel`) **[ARQUIVO]**.

---

## 8. Interface (`.ui`, Custom UI)

- Arquivos `.ui` ficam em `Common/UI/Custom/...`; o código abre com `cmd.append("Pages/X.ui")` **[ARQUIVO]** / **[DOC]**.
- Linguagem com chaves: `Group`, `Label`, `TextButton`, `ProgressBar`; propriedades terminam em `;`; objetos entre parênteses **[ARQUIVO]**.
- Cores: `#RRGGBB` ou `#RRGGBB(alpha)` **[ARQUIVO]**.
- Templates: `$C = "../Common.ui";` e uso `$C.@TextButton #BtnBack { @Text = "Voltar"; }` **[ARQUIVO]**.
- Fundo com textura: `Background: "arquivo.png";` ou `Background: (TexturePath: "x.png", Border: 3);` — `Border` faz o 9-slice **[ARQUIVO]** (Tamework). Estilos de botão usam `PatchStyle(TexturePath: "...", Border: 8)` **[ARQUIVO]**.
- `ProgressBar` com `BarTexturePath` e `EffectTexturePath` **[ARQUIVO]** (inspetor de colono do HyColonies).
- Listas dinâmicas: o Java faz `append("#Rows", "Pages/Row.ui")` e acessa `"#Rows[i]"` **[ARQUIVO]** (BLUEPRINT.md / código do HyColonies).
- O manifest precisa de `IncludesAssetPack: true` **[DOC]** / **[ARQUIVO]**.

Telas que o HyColonies já tem **[ARQUIVO]** (`Common/UI/Custom/Pages/`):

| Arquivo | Uso no código |
|---|---|
| `HyColoniesOverview.ui` | `HyColoniesOverviewPage.LAYOUT_PATH` |
| `HyColoniesPlacement.ui` | `BirdEyePlacementPage.LAYOUT_PATH` |
| `HyColoniesBuildingList.ui` + `HyColoniesBuildingRow.ui` | `ui/BuildingListPage` |
| `HyColoniesBuildingInspector.ui` | `ui/BuildingInspectorPage` |
| `HyColoniesColonistList.ui` + `HyColoniesColonistRow.ui` | `ui/ColonistListPage` |
| `HyColoniesColonistInspector.ui` | `ui/ColonistInspectorPage` |
| `HyColoniesBarBg/Fill/Effect.png` (8×8) | barras de skill do inspetor de colono |

Visual atual: painel escuro azul-ardósia (`#121822`, `#1b2432`, `#18212f`), títulos dourados `#f5d07a`, texto `#eef2f7`/`#c8d6e5`, destaque azul `#8fd3fe` **[ARQUIVO]**. Não há ícones nem molduras com textura ainda; é um visual "painel de sistema", longe do visual quente de madeira/pergaminho do Hytale.

---

## 9. Blueprints dos prédios (formato próprio do HyColonies)

**[ARQUIVO]** `Server/HyColonies/Blueprints/*.json` + `index.json`. Cada blueprint tem `buildingType`, `variantId`, `displayName`, `footprintWidth`, `footprintDepth`, `maxHeight`, `palette` (caractere → material) e `levels[]` com `layers[]` de `rows`.

Materiais (`BlueprintMaterial`): `AIR, STONE_FLOOR, STONE_WALL, WOOD_PLANK, WOOD_LOG, ROOF, FENCE, LANTERN, CRATE, CHEST, CAMPFIRE, FARMLAND, ORE_BLOCK, PATH`. O `SettlementBuilder` converte cada material para blocos vanilla por lista de candidatos (ex.: `WOOD_PLANK` → `Wood_Oak_Planks`, `Wood_Birch_Planks`...) **[ARQUIVO]**. `PATH` vira o mesmo bloco de `STONE_FLOOR` **[ARQUIVO]**.

Isso limita a arte dos prédios: só dá para variar o visual trocando quais blocos vanilla cada material usa, ou pedindo ao bot de código novos materiais (ex.: telhado de escada/laje, vidro, lã colorida, tronco de outra madeira).

Espaço reservado = `footprintWidth × footprintDepth × maxHeight`, e o nível 4 ocupa a pegada inteira **[ARQUIVO]** (medido nos 14 blueprints).

| Prédio | Variantes | Pegada | Altura máx. |
|---|---|---|---|
| Prefeitura | classic, courtyard, fortified | 13×13 | 11 |
| Casa | cottage, l_shape, manor | 9×9 | 9 |
| Cabana do Construtor | workshop, depot | 9×9 | 8 |
| Fazenda | homestead, orchard | 11×11 | 7 |
| Acampamento de Lenhador | sawmill, timberyard | 11×11 | 8 |
| Armazém | depot, vault | 11×11 | 9 |

---

## 10. Resumo: confirmado × incerto

| Tema | Situação |
|---|---|
| Estrutura `Common/` + `Server/`, `IncludesAssetPack` | Confirmado [ARQUIVO] |
| `.blockymodel`: nós, box/quad/none, quaternion, textureLayout | Confirmado [ARQUIVO] |
| 32 unidades = 1 bloco | Inferido (forte) pela hitbox da banheira |
| Densidade 32 px/bloco (props) e 64 px/bloco (personagens) | Documentação [DOC], não conferido no vanilla |
| Limite 255 nós, só cubo/quad, stretch 0,7–1,3 | Documentação [DOC] |
| Textura múltipla de 32 | Documentação [DOC]; quadradas existem [ARQUIVO] |
| Ícone de item 64×64, ícone de modelo 128×128 | Confirmado [ARQUIVO] |
| Geração automática de ícone pelo jogo | Inferido |
| Bloco com `BlockType`, `DrawType: Model`, `CustomModel`, hitbox | Confirmado [ARQUIVO] |
| NPC: role `Appearance` → `Server/Models` → attachments/cosméticos | Confirmado [ARQUIVO] para humanos |
| Kweebec aceitar cosméticos/attachments do jogador | **Incerto** — precisa do `Assets.zip` |
| `.ui`: local, sintaxe, templates, 9-slice | Confirmado [ARQUIVO] |

## 11. Arquivos do `Assets.zip` que valeria copiar do Odyssey (se precisar)

Não acessei o notebook. Se for preciso confirmar o vanilla, basta copiar do `Assets.zip` (em `D:\Hytale\Hytale\install\release\package\game\latest`) só estes itens, para `D:\` e depois para o box:

1. `Server/Models/**/Kweebec*.json` — aparência, anexos e animações dos Kweebecs.
2. `Common/NPC/**/Kweebec*/**` — `.blockymodel`, texturas e `.blockyanim` dos Kweebecs.
3. `Server/Models/**/Player.json` e `Common/Characters/Player.blockymodel` — rig humano de referência.
4. `Common/Items/Weapons/Staff/Wood.blockymodel` + `Wood_default.png` e `Common/Icons/ItemsGenerated/Weapon_Staff_Wood.png` — base atual das City Canes.
5. `Common/Cosmetics/{Head,Capes,Overtops,Undertops,Pants,Shoes}/**` — lista de peças nativas para roupas de profissão (só nomes já bastam: um índice).
6. `Common/UI/Custom/Common.ui` e algumas texturas de painel/botão do jogo — estilo nativo de UI.
7. Definições de blocos vanilla de construção (telhados, escadas, lajes, vidros, lãs): `Server/Item/Items/**` de telhado/escada — para saber quais blocos existem para melhorar os prédios.
8. Alternativa leve: só a listagem (`unzip -l Assets.zip`) já resolve boa parte das dúvidas de caminho e nome.
