package com.hycolonies.core.building;

import com.hycolonies.core.Commodity;

import java.util.List;
import java.util.Locale;

/**
 * Defines which blocks are allowed as light/soft decor inside a building's reserved max-level
 * footprint. On upgrade, soft decor is safely collected and returned to the colony stock/chest;
 * any non-whitelisted player block blocks the upgrade instead of ever being demolished.
 */
public final class SoftDecorWhitelist {

    public enum Classification {
        /** Empty air or replaceable natural ground cover (grass, weeds). */
        EMPTY_OR_NATURAL,
        /** Light/soft decor allowed in reserved areas and collected on upgrade. */
        SOFT_DECOR,
        /** Solid or non-whitelisted block placed by a player; blocks upgrade. */
        BLOCKING_PLAYER_BLOCK
    }

    private static final List<String> NATURAL_TOKENS = List.of(
            "empty", "air", "soil_grass", "plant_grass", "tall_grass", "weeds", "flower", "fern", "snow_layer"
    );

    /**
     * Whitelist of soft decor categories: garden plots, fences, paths, lamps/lanterns/torches, benches.
     */
    private static final List<String> SOFT_DECOR_TOKENS = List.of(
            "farmland", "soil_dirt_tilled", "garden", "crop", "planter",
            "fence", "gate",
            "path", "soil_path", "soil_pathway", "gravel", "cobble_path", "stepping", "pebbles",
            "lantern", "torch", "lamp", "light_post", "post_light", "brazier", "campfire",
            "bench", "chair", "stool", "seat",
            "flower_bed", "plant_flower", "leaves", "plant_leaves", "hedge"
    );

    private SoftDecorWhitelist() {
    }

    public static Classification classify(String blockId) {
        if (blockId == null || blockId.isBlank()) {
            return Classification.EMPTY_OR_NATURAL;
        }
        String norm = blockId.trim().toLowerCase(Locale.ROOT);
        for (String token : NATURAL_TOKENS) {
            if (norm.equals(token) || norm.contains(token)) {
                return Classification.EMPTY_OR_NATURAL;
            }
        }
        for (String token : SOFT_DECOR_TOKENS) {
            if (norm.contains(token)) {
                return Classification.SOFT_DECOR;
            }
        }
        return Classification.BLOCKING_PLAYER_BLOCK;
    }

    public static boolean isAllowedInReservedArea(String blockId) {
        return classify(blockId) != Classification.BLOCKING_PLAYER_BLOCK;
    }

    public static boolean isSoftDecor(String blockId) {
        return classify(blockId) == Classification.SOFT_DECOR;
    }

    /**
     * Maps a collected soft-decor block back into a colony commodity credit (in addition to
     * recording the exact recovered block ID in the colony's recovered-decor chest log).
     */
    public static Commodity recoveryCommodityFor(String blockId) {
        if (blockId == null) {
            return Commodity.TIMBER;
        }
        String norm = blockId.toLowerCase(Locale.ROOT);
        if (norm.contains("farmland") || norm.contains("tilled") || norm.contains("garden") || norm.contains("crop")) {
            return Commodity.FOOD;
        }
        if (norm.contains("path") || norm.contains("gravel") || norm.contains("pebble") || norm.contains("stone")) {
            return Commodity.STONE;
        }
        if (norm.contains("lantern") || norm.contains("lamp")) {
            return Commodity.ORE;
        }
        return Commodity.TIMBER;
    }
}
