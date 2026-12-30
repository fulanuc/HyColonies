package com.hycolonies.core.building;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Single source of truth for the native Hytale 0.8.3 block ids used by every {@link BlueprintMaterial}
 * (and the extra stage-builder materials FORGE and BANNER).
 *
 * <p>Every id listed here was checked against the vanilla 0.8.3 block catalog (3194 blocks extracted
 * from {@code Assets.zip}). {@code NativeBlockIdsCatalogTest} re-checks the whole table against the
 * checked-in list {@code src/test/resources/vanilla_block_ids_0.8.3.txt}.</p>
 *
 * <p>Resolution order at runtime: primary id, then the same-category fallbacks, then the safe default
 * of the material class. There is deliberately no free keyword search over the block map, so a
 * material can never resolve to an unrelated category (for example "chest" matching
 * {@code Armor_*_Chest}).</p>
 */
public final class NativeBlockPalette {

    /** Palette key used by the procedural stage builder for its forge prop. */
    public static final String FORGE = "FORGE";
    /** Palette key used by the procedural stage builder for its banner prop. */
    public static final String BANNER = "BANNER";

    /**
     * @param primary      preferred native id (also the logistics item id)
     * @param fallbacks    same-category alternatives, tried in order
     * @param safeDefault  last-resort block of the same material class, always a real vanilla block
     */
    public record Entry(String primary, List<String> fallbacks, String safeDefault) {
        /** All ids in resolution order: primary, fallbacks, safe default (no duplicates). */
        public List<String> resolutionOrder() {
            List<String> out = new ArrayList<>();
            out.add(primary);
            for (String f : fallbacks) {
                if (!out.contains(f)) {
                    out.add(f);
                }
            }
            if (!out.contains(safeDefault)) {
                out.add(safeDefault);
            }
            return List.copyOf(out);
        }
    }

    private static final Map<String, Entry> ENTRIES = new LinkedHashMap<>();
    private static final Map<String, String> LEGACY_IDS = new LinkedHashMap<>();

    private static void put(String key, String primary, String safeDefault, String... fallbacks) {
        ENTRIES.put(key, new Entry(primary, List.of(fallbacks), safeDefault));
    }

    static {
        put("STONE_FLOOR", "Rock_Stone_Cobble", "Rock_Stone", "Rock_Basalt_Cobble", "Rock_Marble");
        put("STONE_WALL", "Rock_Stone_Brick", "Rock_Stone", "Rock_Stone_Cobble", "Rock_Sandstone_Brick");
        put("WOOD_PLANK", "Wood_Softwood_Planks", "Wood_Softwood_Planks",
                "Wood_Hardwood_Planks", "Wood_Lightwood_Planks", "Wood_Darkwood_Planks");
        put("WOOD_LOG", "Wood_Oak_Trunk", "Wood_Oak_Trunk", "Wood_Birch_Trunk", "Wood_Oak_Trunk_Full");
        put("ROOF", "Wood_Softwood_Roof", "Wood_Softwood_Planks", "Wood_Hardwood_Roof", "Wood_Darkwood_Roof");
        // Shaped roof pieces (same NESW variant rotation as the base roof piece).
        put("ROOF_STEEP", "Wood_Softwood_Roof_Steep", "Wood_Softwood_Roof",
                "Wood_Hardwood_Roof_Steep", "Wood_Softwood_Roof", "Wood_Softwood_Planks");
        put("ROOF_SHALLOW", "Wood_Softwood_Roof_Shallow", "Wood_Softwood_Roof",
                "Wood_Hardwood_Roof_Shallow", "Wood_Softwood_Roof", "Wood_Softwood_Planks");
        put("ROOF_FLAT", "Wood_Softwood_Roof_Flat", "Wood_Softwood_Roof",
                "Wood_Hardwood_Roof_Flat", "Wood_Softwood_Roof", "Wood_Softwood_Planks");
        put("ROOF_SLATE", "Rock_Slate_Brick_Roof", "Rock_Slate_Brick", "Build_Grey_Roof", "Build_GreyDark_Roof");
        put("ROOF_SLATE_STEEP", "Rock_Slate_Brick_Roof_Steep", "Rock_Slate_Brick_Roof",
                "Rock_Slate_Cobble_Roof_Steep", "Build_Grey_Roof_Steep", "Rock_Slate_Brick_Roof", "Rock_Slate_Brick");
        put("ROOF_SLATE_SHALLOW", "Rock_Slate_Brick_Roof_Shallow", "Rock_Slate_Brick_Roof",
                "Rock_Slate_Cobble_Roof_Shallow", "Build_Grey_Roof_Shallow", "Rock_Slate_Brick_Roof", "Rock_Slate_Brick");
        put("ROOF_SLATE_FLAT", "Rock_Slate_Brick_Roof_Flat", "Rock_Slate_Brick_Roof",
                "Rock_Slate_Cobble_Roof_Flat", "Build_Grey_Roof_Flat", "Rock_Slate_Brick_Roof", "Rock_Slate_Brick");
        // Medieval style pack: plaster infill (reboco) of half-timbered walls.
        put("PLASTER", "Soil_Clay_Smooth_White", "Soil_Clay_Smooth_Yellow", "Soil_Clay_Smooth_Yellow");
        put("PLASTER_TIMBER", "Wood_Village_Wall_Full", "Wood_Village_Wall_Full", "Soil_Clay_Smooth_White");
        put("WOOD_BEAM", "Wood_Hardwood_Beam", "Wood_Softwood_Beam", "Wood_Oak_Trunk");
        put("WOOD_BRANCH", "Wood_Oak_Branch_Short", "Wood_Oak_Branch_Long", "Wood_Hardwood_Beam");
        put("WOOD_HALF", "Wood_Hardwood_Planks_Half", "Wood_Softwood_Planks_Half", "Wood_Hardwood_Planks");
        put("ROOF_HOLLOW", "Wood_Hardwood_Roof_Hollow", "Wood_Softwood_Roof_Hollow", "Wood_Hardwood_Roof");
        put("STONE_WALL_THIN", "Rock_Stone_Cobble_Wall", "Rock_Stone_Cobble", "Rock_Stone_Brick");
        put("STONE_BRICK_MOSSY", "Rock_Stone_Brick_Mossy", "Rock_Stone_Brick", "Rock_Stone_Cobble");
        put("STONE_COBBLE_MOSSY", "Rock_Stone_Cobble_Mossy", "Rock_Stone_Cobble", "Rock_Stone_Brick");
        put("VINE_WALL", "Plant_Vine_Wall", "Plant_Vine", "Plant_Moss_Rug_Green_Dark");
        put("VINE_HANG", "Plant_Vine", "Plant_Vine_Wall", "Plant_Moss_Rug_Green_Dark");
        put("MOSS_RUG", "Plant_Moss_Rug_Green_Dark", "Plant_Moss_Rug_Red", "Plant_Moss_Rug_Green_Dark");
        put("BUSH", "Plant_Bush_Green", "Plant_Bush", "Plant_Fern_Forest");
        put("FERN", "Plant_Fern_Forest", "Plant_Fern", "Plant_Bush_Green");
        put("GRASS_TALL", "Plant_Grass_Lush_Tall", "Plant_Grass_Lush_Tall", "Plant_Fern_Forest");
        put("WINDOW_TAVERN", "Furniture_Tavern_Window", "Furniture_Village_Window", "Furniture_Village_Window");
        put("ROOF_REDWOOD", "Wood_Redwood_Roof", "Wood_Softwood_Roof", "Wood_Softwood_Roof");
        put("ROOF_REDWOOD_STEEP", "Wood_Redwood_Roof_Steep", "Wood_Redwood_Roof", "Wood_Softwood_Roof");
        put("ROOF_REDWOOD_HOLLOW", "Wood_Redwood_Roof_Hollow", "Wood_Redwood_Roof", "Wood_Softwood_Roof");
        put("BEAM_GOLDENWOOD", "Wood_Goldenwood_Beam", "Wood_Hardwood_Beam", "Wood_Oak_Trunk");
        put("FENCE_GOLDENWOOD", "Wood_Goldenwood_Fence", "Wood_Softwood_Fence", "Wood_Softwood_Planks");
        put("PILLAR_STONE_BASE", "Rock_Stone_Brick_Pillar_Base", "Rock_Stone_Brick", "Rock_Stone_Brick");
        put("PILLAR_STONE_MIDDLE", "Rock_Stone_Brick_Pillar_Middle", "Rock_Stone_Brick", "Rock_Stone_Brick");
        put("STONE_BRICK_WALL", "Rock_Stone_Brick_Wall", "Rock_Stone_Brick", "Rock_Stone_Brick");
        put("SANDSTONE_RED_WALL", "Rock_Sandstone_Red_Brick_Wall", "Rock_Stone_Brick_Wall", "Rock_Stone_Brick");
        put("RUNIC_TEAL_BRICK", "Rock_Runic_Teal_Brick", "Rock_Stone_Brick", "Rock_Stone_Brick");
        put("RUNIC_TEAL_HALF", "Rock_Runic_Teal_Brick_Half", "Rock_Runic_Teal_Brick", "Rock_Stone_Brick");
        put("STAIRS_RUNIC_TEAL", "Rock_Runic_Teal_Brick_Stairs", "Rock_Runic_Teal_Brick", "Rock_Stone_Brick");
        put("LANTERN_CEILING", "Deco_Lantern_Ceiling", "Deco_Lantern", "Deco_Lantern");
        put("IRON_BARS", "Deco_Iron_Bars", "Rock_Stone_Brick", "Rock_Stone_Brick");
        put("FLOWER_RED", "Plant_Flower_Common_Red", "Plant_Flower_Bushy_Red", "Plant_Flower_Common_Blue");
        put("FLOWER_BLUE", "Plant_Flower_Common_Blue", "Plant_Flower_Bushy_Blue", "Plant_Flower_Common_Red");
        put("FLOWER_YELLOW", "Plant_Flower_Common_Yellow", "Plant_Flower_Bushy_Yellow", "Plant_Flower_Common_Red");
        put("GRAVEL", "Soil_Gravel", "Rock_Stone_Cobble", "Rock_Stone_Cobble");
        put("GRAVEL_MOSSY", "Soil_Gravel_Mossy", "Soil_Gravel", "Rock_Stone_Cobble");

        // Door block for doorways (vanilla doors are passable when opened by the player).
        put("DOOR", "Furniture_Tavern_Door", "Furniture_Village_Door", "Furniture_Lumberjack_Door", "Furniture_Village_Door");
        put("FENCE", "Wood_Softwood_Fence", "Wood_Softwood_Planks", "Wood_Hardwood_Fence", "Wood_Darkwood_Fence");
        put("GLASS", "Furniture_Village_Window", "Furniture_Crude_Window",
                "Furniture_Lumberjack_Window", "Furniture_Ancient_Window", "Glass_Test_White");
        put("LANTERN", "Deco_Lantern", "Furniture_Crude_Torch", "Deco_Lantern_Ceiling", "Furniture_Crude_Torch");
        // No vanilla wall lantern/sconce in 0.8.3. Wood_Torch_Wall is the wall-mounted light; default support is North, so the flame points South.
        put("WALL_LANTERN", "Wood_Torch_Wall", "Furniture_Crude_Torch", "Deco_Lantern");
        put("CRATE", "Furniture_Village_Crate", "Wood_Softwood_Planks", "Furniture_Ancient_Crate");
        // Small (single-cell, 18 slots) chests: warehouse blueprints place chests side by side, and the
        // *_Large chests are double chests whose hitbox spans two blocks.
        put("CHEST", "Furniture_Village_Chest_Small", "Furniture_Crude_Chest_Small", "Furniture_Crude_Chest_Small");
        // Furniture_Crude_Brazier is the vanilla lit campfire (Campfire model, fire animation and particles).
        put("CAMPFIRE", "Furniture_Crude_Brazier", "Furniture_Crude_Brazier", "Furniture_Village_Brazier");
        put("FARMLAND", "Soil_Dirt_Tilled", "Soil_Dirt", "Soil_Dirt");
        put("HAY_BALE", "Ingredient_Hay", "Ingredient_Hay", "Plant_Hay_Bundle");
        put("FLOWER_BED", "Plant_Flower_Bushy_Yellow", "Plant_Flower_Bushy_Yellow",
                "Plant_Flower_Bushy_Red", "Plant_Flower_Bushy_Blue", "Plant_Flower_Common_Blue");
        put("LEAVES", "Plant_Leaves_Oak", "Plant_Leaves_Oak", "Plant_Leaves_Birch", "Plant_Leaves_Ash");
        put("ORE_BLOCK", "Ore_Iron_Stone", "Rock_Stone_Cobble", "Ore_Copper_Stone", "Ore_Gold_Stone", "Rock_Stone_Cobble");
        put("PATH", "Soil_Pathway", "Rock_Stone_Cobble", "Soil_Pathway_Half", "Rock_Stone_Cobble");
        put(FORGE, "Bench_Furnace", "Rock_Stone_Brick", "Rock_Basalt_Brick", "Rock_Stone_Brick");
        // Banner prop. The logistics id stays the vanilla hanging banner; at placement time
        // SettlementBuilder swaps in the colony's pre-tinted HyColonies_Colony_Banner state when that
        // custom block is loaded, and keeps this vanilla banner otherwise.
        // Medieval interior pack (0.1.4). Primary ids and alternatives from docs/art/MEDIEVAL_INTERIOR_PACK.md;
        // every primary id exists in vanilla 0.8.3.
        put("BED_CRUDE", "Furniture_Crude_Bed", "Furniture_Kweebec_Bed", "Furniture_Kweebec_Bed");
        put("BED", "Furniture_Village_Bed", "Furniture_Tavern_Bed", "Furniture_Tavern_Bed");
        put("TABLE", "Furniture_Village_Table", "Furniture_Tavern_Table", "Furniture_Tavern_Table");
        put("CHAIR", "Furniture_Village_Chair", "Furniture_Tavern_Chair", "Furniture_Tavern_Chair");
        put("STOOL", "Furniture_Village_Stool", "Furniture_Crude_Stool", "Furniture_Crude_Stool");
        put("SHELF", "Furniture_Village_Shelf_Full", "Furniture_Tavern_Shelf", "Furniture_Tavern_Shelf");
        put("BOOKCASE", "Furniture_Village_Bookcase", "Furniture_Bookshelf_Single", "Furniture_Bookshelf_Single");
        put("BARREL", "Furniture_Tavern_Barrel", "Furniture_Ancient_Barrel", "Furniture_Ancient_Barrel");
        put("WARDROBE", "Furniture_Village_Wardrobe", "Furniture_Tavern_Wardrobe", "Furniture_Tavern_Wardrobe");
        put("BUILDER_BENCH", "Bench_Builders", "Bench_WorkBench", "Bench_WorkBench");
        put("WORKBENCH", "Bench_WorkBench", "Bench_Builders", "Bench_Builders");
        put("SAW_BENCH", "Bench_Lumbermill", "Bench_WorkBench", "Bench_WorkBench");
        put("FARM_BENCH", "Bench_Farming", "Bench_WorkBench", "Bench_WorkBench");
        put("MAP", "Deco_Map", "Deco_Book_Pile_Small", "Deco_Book_Pile_Small");
        put("RUG", "Plant_Moss_Rug_Red", "Plant_Moss_Rug_Green", "Plant_Moss_Rug_Green");
        put("CANDLE", "Furniture_Tavern_Candle", "Furniture_Crude_Candle", "Furniture_Crude_Candle");
        put("PLANTER", "Furniture_Village_Planter", "Furniture_Village_Pot", "Furniture_Village_Pot");
        // Entrances (0.1.4)
        put("STAIRS_STONE", "Rock_Stone_Cobble_Stairs", "Rock_Stone_Cobble", "Rock_Stone_Brick_Stairs", "Rock_Stone_Cobble");
        // Plank stairs from the Wood_Softwood_Planks set, the same planks as WOOD_PLANK.
        put("STAIRS_WOOD", "Wood_Softwood_Stairs", "Wood_Softwood_Planks", "Wood_Softwood_Stairs", "Wood_Softwood_Planks");
        put("SLAB_STONE", "Rock_Stone_Cobble_Half", "Rock_Stone_Cobble", "Rock_Stone_Brick_Half", "Rock_Stone_Cobble");
        put("SIGN", "Furniture_Village_Sign", "Furniture_Tavern_Sign", "Furniture_Tavern_Sign");
        put(BANNER, "Furniture_Human_Ruins_Banner", "Wood_Oak_Trunk", "Furniture_Outlander_Banner", "Wood_Oak_Trunk");

        put("COUNTER", "Furniture_Village_Counter", "Furniture_Village_Counter");
        put("TAVERN_BENCH", "Furniture_Tavern_Bench", "Furniture_Village_Stool");
        put("MUG", "Deco_Mug", "Deco_Mug");

        // Ids used by earlier HyColonies builds (never existed in vanilla, or were the wrong block).
        // Kept so requests/stock saved with the old ids still map back to their material.
        LEGACY_IDS.put("stone_cobble", "STONE_FLOOR");
        LEGACY_IDS.put("stone_brick", "STONE_WALL");
        LEGACY_IDS.put("wood_planks", "WOOD_PLANK");
        LEGACY_IDS.put("wood_oak_planks", "WOOD_PLANK");
        LEGACY_IDS.put("wood_log", "WOOD_LOG");
        LEGACY_IDS.put("wood_roof", "ROOF");
        LEGACY_IDS.put("wood_fence", "FENCE");
        LEGACY_IDS.put("wood_oak_fence", "FENCE");
        LEGACY_IDS.put("furniture_crude_window", "GLASS");
        LEGACY_IDS.put("torch_lantern", "LANTERN");
        LEGACY_IDS.put("furniture_crude_lantern", "LANTERN");
        LEGACY_IDS.put("furniture_crate", "CRATE");
        LEGACY_IDS.put("furniture_chest", "CHEST");
        LEGACY_IDS.put("furniture_crude_chest", "CHEST");
        LEGACY_IDS.put("campfire", "CAMPFIRE");
        LEGACY_IDS.put("soil_farmland", "FARMLAND");
        LEGACY_IDS.put("plant_hay_bundle", "HAY_BALE");
        LEGACY_IDS.put("stone_ore", "ORE_BLOCK");
        LEGACY_IDS.put("stone_path", "PATH");
    }

    private NativeBlockPalette() {
    }

    public static Map<String, Entry> entries() {
        return Map.copyOf(ENTRIES);
    }

    public static Entry entry(String key) {
        return ENTRIES.get(key);
    }

    public static Entry entry(BlueprintMaterial material) {
        return material == null ? null : ENTRIES.get(material.name());
    }

    /** Canonical native id for a material, or empty string for AIR / unknown. */
    public static String primaryId(BlueprintMaterial material) {
        Entry e = entry(material);
        return e == null ? "" : e.primary();
    }

    public static String safeDefault(String key) {
        Entry e = ENTRIES.get(key);
        return e == null ? "Rock_Stone" : e.safeDefault();
    }

    /**
     * Finds the material whose primary id (or legacy id) equals {@code itemId}.
     */
    public static Optional<BlueprintMaterial> materialForItemId(String itemId) {
        if (itemId == null || itemId.isBlank()) {
            return Optional.empty();
        }
        String norm = itemId.trim().toLowerCase(Locale.ROOT);
        for (BlueprintMaterial m : BlueprintMaterial.values()) {
            Entry e = entry(m);
            if (m != BlueprintMaterial.AIR && e != null && e.primary().toLowerCase(Locale.ROOT).equals(norm)) {
                return Optional.of(m);
            }
        }
        String legacy = LEGACY_IDS.get(norm);
        if (legacy != null) {
            try {
                return Optional.of(BlueprintMaterial.valueOf(legacy));
            } catch (IllegalArgumentException ignored) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }
}
