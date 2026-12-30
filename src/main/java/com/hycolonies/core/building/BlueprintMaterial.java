package com.hycolonies.core.building;

import java.util.Optional;

/**
 * Abstract architectural material palette shared between JSON blueprints, pure core tests,
 * Hytale world materialization, translucent hologram preview rendering, and the request system.
 */
public enum BlueprintMaterial {
    AIR,
    STONE_FLOOR,
    STONE_WALL,
    WOOD_PLANK,
    WOOD_LOG,
    ROOF,
    ROOF_STEEP,
    ROOF_SHALLOW,
    ROOF_FLAT,
    ROOF_SLATE,
    ROOF_SLATE_STEEP,
    ROOF_SLATE_SHALLOW,
    ROOF_SLATE_FLAT,
    FENCE,
    GLASS,
    LANTERN,
    CRATE,
    CHEST,
    CAMPFIRE,
    FARMLAND,
    HAY_BALE,
    FLOWER_BED,
    LEAVES,
    ORE_BLOCK,
    PATH,
    /** Light plaster infill of medieval half-timbered (enxaimel) walls. */
    PLASTER,
    /** Door block placed in a doorway (optional "DOOR:FACE" sets the facing). */
    DOOR,
    /** Colony banner slot ("BANNER" or "BANNER:FACE"); FACE is the direction the cloth faces. */
    BANNER,
    // Medieval interior pack (0.1.4). FACE = direction the front of the piece points.
    BED_CRUDE,
    BED,
    TABLE,
    CHAIR,
    STOOL,
    SHELF,
    BOOKCASE,
    BARREL,
    WARDROBE,
    BUILDER_BENCH,
    WORKBENCH,
    SAW_BENCH,
    FARM_BENCH,
    MAP,
    RUG,
    CANDLE,
    PLANTER,
    // Entrances (0.1.4)
    /** Stone stairs, walkable; :FACE is the direction the steps climb toward. */
    STAIRS_STONE,
    /** Plank stairs, walkable; same climb rotation as STAIRS_STONE. */
    STAIRS_WOOD,
    /** Stone slab, walkable. */
    SLAB_STONE,
    /** Wall/standing sign; :FACE is the direction the sign faces. */
    SIGN,
    /** Cream plaster with timber strips. Does not replace PLASTER. */
    PLASTER_TIMBER,
    WOOD_BEAM,
    WOOD_BRANCH,
    WOOD_HALF,
    ROOF_HOLLOW,
    STONE_WALL_THIN,
    STONE_BRICK_MOSSY,
    STONE_COBBLE_MOSSY,
    VINE_WALL,
    VINE_HANG,
    MOSS_RUG,
    BUSH,
    FERN,
    GRASS_TALL,
    /** Wall torch. FACE is the direction the flame points, away from the wall. */
    WALL_LANTERN,
    WINDOW_TAVERN,
    ROOF_REDWOOD, ROOF_REDWOOD_STEEP, ROOF_REDWOOD_HOLLOW,
    BEAM_GOLDENWOOD, FENCE_GOLDENWOOD,
    PILLAR_STONE_BASE, PILLAR_STONE_MIDDLE, STONE_BRICK_WALL, SANDSTONE_RED_WALL,
    RUNIC_TEAL_BRICK, RUNIC_TEAL_HALF, STAIRS_RUNIC_TEAL,
    LANTERN_CEILING, IRON_BARS,
    FLOWER_RED, FLOWER_BLUE, FLOWER_YELLOW,
    GRAVEL, GRAVEL_MOSSY,
    // Tavern furniture (0.1.17)
    COUNTER, TAVERN_BENCH,
    /** Small mug; can stand on top of a table or counter. */
    MUG;

    public BuildStage defaultBuildStage(int dy) {
        if (this == AIR) {
            return BuildStage.CLEAR;
        }
        if (FurnitureFootprint.isFurniture(this)) {
            return BuildStage.INTERIOR;
        }
        if (dy <= 0 || this == STONE_FLOOR || this == PATH || this == WOOD_LOG) {
            return BuildStage.FRAME;
        }
        if (this == BANNER) {
            return BuildStage.DECORATE;
        }
        if (isBlueprintFoliage()) {
            return BuildStage.DECORATE;
        }
        if (this == STONE_WALL || this == WOOD_PLANK || this == PLASTER || this == PLASTER_TIMBER || this == DOOR || this == ORE_BLOCK || this == GLASS
                || this == STONE_WALL_THIN || this == STONE_BRICK_MOSSY || this == STONE_COBBLE_MOSSY || this == WOOD_HALF) {
            return BuildStage.SOLID;
        }
        return BuildStage.DECORATE;
    }

    public boolean isLightSource() {
        return this == LANTERN || this == CAMPFIRE || this == CANDLE || this == WALL_LANTERN;
    }

    /** Foliage written by the blueprint. Vegetation clearing must not remove it when it stays in the new plan. */
    public boolean isBlueprintFoliage() {
        return this == VINE_WALL || this == VINE_HANG || this == MOSS_RUG || this == BUSH || this == FERN || this == GRASS_TALL
                || this == LEAVES || this == FLOWER_BED || this == RUG
                || this == FLOWER_RED || this == FLOWER_BLUE || this == FLOWER_YELLOW;
    }

    public boolean isSoftDecor() {
        return this == STAIRS_STONE || this == STAIRS_WOOD || this == SLAB_STONE || this == RUG || this == BANNER || this == FLOWER_BED || this == LEAVES || this == FENCE || this == PATH || this == LANTERN || this == FARMLAND
                || this == WOOD_BRANCH || this == WALL_LANTERN || isBlueprintFoliage();
    }

    /**
     * Canonical item/block identifier used by the logistics Request System, Warehouse, and Couriers.
     */
    public String defaultItemId() {
        return NativeBlockPalette.primaryId(this);
    }

    public static Optional<BlueprintMaterial> fromItemId(String itemId) {
        if (itemId == null || itemId.isBlank()) {
            return Optional.empty();
        }
        return NativeBlockPalette.materialForItemId(itemId);
    }
}
