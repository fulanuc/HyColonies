# Bandeira e identidade da colônia: arte necessária

Este documento lista a arte que o HyColonies espera para a bandeira/identidade da colônia.
Os ids abaixo já estão no código (`EmblemPattern`), mas **nenhum arquivo de arte existe ainda**:
os marcadores do mapa usam ícones vanilla como substitutos, e o estandarte no mundo usa o banner vanilla.

## Paleta (16 cores)

| id | Nome | Hex | Lã vanilla usada como tecido |
|---|---|---|---|
| white | Branco | #F2F2F2 | Cloth_Block_Wool_White |
| light_gray | Cinza Claro | #B8BCC2 | Cloth_Block_Wool_Gray_Light |
| gray | Cinza | #6E7378 | Cloth_Block_Wool_Gray |
| black | Preto | #23252A | Cloth_Block_Wool_Black |
| red | Vermelho | #C8322E | Cloth_Block_Wool_Red |
| light_red | Vermelho Claro | #F08A80 | Cloth_Block_Wool_Red_Light |
| orange | Laranja | #E8862A | Cloth_Block_Wool_Orange |
| yellow | Amarelo | #F2CF3E | Cloth_Block_Wool_Yellow |
| light_green | Verde Claro | #8ED35A | Cloth_Block_Wool_Green_Light |
| green | Verde | #3E8E41 | Cloth_Block_Wool_Green |
| cyan | Ciano | #2FB5B5 | Cloth_Block_Wool_Cyan |
| light_blue | Azul Claro | #7FC4F0 | Cloth_Block_Wool_Blue_Light |
| blue | Azul | #2F55B8 | Cloth_Block_Wool_Blue |
| purple | Roxo | #7B3FB5 | Cloth_Block_Wool_Purple |
| pink | Rosa | #EE8FC0 | Cloth_Block_Wool_Pink |
| light_orange | Laranja Claro | #F5B874 | Cloth_Block_Wool_Orange_Light |

## Padrões de emblema (16)

plain, stripes_v, stripes_h, cross, saltire, chevron, border, circle, diamond, triangle, sun, tree, star, crescent, tower, wheat.

## Arquivos pedidos

Para cada padrão `<p>`:

1. **Textura do estandarte** (banner pendurado), em escala de cinza/máscara para tingir com a cor primária e a secundária:
   `src/main/resources/Common/Blocks/HyColonies/Flags/Banner_<p>.png`
   - Base: reaproveitar o modelo vanilla `Blocks/Decorative_Sets/Human_Ruins/Banner.blockymodel` (64x128 de textura).
   - Ideal: duas máscaras, `Banner_<p>_primary.png` e `Banner_<p>_secondary.png`, para o emblema ter duas cores.
2. **Ícone do mapa do mundo** (marcador da colônia), 32x32 ou 64x64 PNG com fundo transparente:
   `src/main/resources/Common/UI/WorldMap/MapMarkers/HyColonies_Colony_<p>.png`
   - Hoje o marcador da colônia usa o vanilla `Home.png`. Os prédios usam `Prefab.png` (construído) e `Coordinate.png` (planejado); os colonos usam `Player.png` e os guardas `HuntSite.png`.
   - Opcional: um ícone por tipo de prédio, `HyColonies_Building_<tipo>.png` (town_hall, house, builder_hut, farm, lumber_camp, warehouse, courier_hut).
3. **Ícone de interface** (tela "Planta da cidade" e futura tela da bandeira), 64x64 PNG:
   `src/main/resources/Common/UI/Custom/Pages/Flags/Emblem_<p>.png`

## Bloco do estandarte no mundo

O Hytale 0.8.3 não tem banner tingível. O mais próximo é `Furniture_Human_Ruins_Banner` (estandarte pendurado das ruínas humanas, azul escuro com desenho claro). Hoje cada estandarte da colônia é esse banner sobre um poste `Wood_Softwood_Fence`, com um bloco de lã `Cloth_Block_Wool_<cor>` ao lado mostrando a cor da colônia.
Um bloco próprio `HyColonies_Colony_Banner` (modelo do banner vanilla, textura tingível por colônia) resolveria isso; fica como pedido de arte/asset.

## Guardas

Os guardas usam o mesmo modelo dos colonos (`Kweebec_Rootling`). A identidade da colônia neles hoje é só a cor e o prefixo do nome acima da cabeça. Um tabardo/escudo com a cor da colônia seria arte futura.
