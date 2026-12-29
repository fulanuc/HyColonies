package com.hycolonies.core.building;

import java.util.Locale;

/**
 * Terrain vegetation that builders remove inside a building footprint before construction (0.1.5):
 * grass, flowers, petals, ferns, low bushes, brambles, saplings, moss, reeds, crops and vines.
 * Trees (trunks), leaves and solid blocks are not vegetation here.
 */
public final class VegetationClearing {

    private static final String[] PREFIXES = {
            "plant_grass", "plant_flower", "plant_bush", "plant_fern", "plant_petals",
            "plant_lavender", "plant_sunflower", "plant_bramble", "plant_sapling", "plant_moss",
            "plant_reeds", "plant_crop", "plant_vine", "plant_roots", "plant_seaweed_grass"
    };

    private VegetationClearing() {
    }

    /** Plants, leaves and tall vegetation that should not stay inside a building. */
    public static boolean isPlantOrLeaves(String blockId) {
        if (blockId == null || blockId.isBlank()) {
            return false;
        }
        String id = blockId.trim().toLowerCase(Locale.ROOT);
        if (id.startsWith("plant_moss_rug")) {
            return false;
        }
        return id.startsWith("plant_") || id.contains("leaves") || id.contains("vine");
    }

    public static boolean isVegetation(String blockId) {
        if (blockId == null || blockId.isBlank()) {
            return false;
        }
        String id = blockId.trim().toLowerCase(Locale.ROOT);
        if (id.startsWith("plant_moss_rug")) {
            // Colony rugs are furniture, not terrain.
            return false;
        }
        for (String p : PREFIXES) {
            if (id.startsWith(p)) {
                return true;
            }
        }
        return id.contains("tall_grass") || id.contains("weeds");
    }
}
