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
    BANNER;

    public BuildStage defaultBuildStage(int dy) {
        if (this == AIR) {
            return BuildStage.CLEAR;
        }
        if (dy <= 0 || this == STONE_FLOOR || this == PATH || this == WOOD_LOG) {
            return BuildStage.FRAME;
        }
        if (this == BANNER) {
            return BuildStage.DECORATE;
        }
        if (this == STONE_WALL || this == WOOD_PLANK || this == PLASTER || this == DOOR || this == ORE_BLOCK || this == GLASS) {
            return BuildStage.SOLID;
        }
        return BuildStage.DECORATE;
    }

    public boolean isLightSource() {
        return this == LANTERN || this == CAMPFIRE;
    }

    public boolean isSoftDecor() {
        return this == BANNER || this == FLOWER_BED || this == LEAVES || this == FENCE || this == PATH || this == LANTERN || this == FARMLAND;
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
