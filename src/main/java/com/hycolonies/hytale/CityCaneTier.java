package com.hycolonies.hytale;

import java.util.Locale;
import java.util.Optional;

/**
 * 4-tier evolving City Cane progression across Hytale's 4 biomes/zones.
 * Holding a City Cane unlocks bird's-eye colony placement with tier-scaled reach and camera height.
 */
public enum CityCaneTier {

    TIER_1(
            1,
            "HyColonies_City_Cane_T1",
            "City Cane (Tier 1 - Emerald)",
            "Emerald Wilds (Zone 1)",
            "Rock_Gem_Emerald",
            20,
            22
    ),
    TIER_2(
            2,
            "HyColonies_City_Cane_T2",
            "City Cane (Tier 2 - Zephyr)",
            "Howling Sands (Zone 2)",
            "Rock_Gem_Zephyr",
            28,
            26
    ),
    TIER_3(
            3,
            "HyColonies_City_Cane_T3",
            "City Cane (Tier 3 - Sapphire)",
            "Whisperfrost Frontiers (Zone 3)",
            "Rock_Gem_Sapphire",
            36,
            30
    ),
    TIER_4(
            4,
            "HyColonies_City_Cane_T4",
            "City Cane (Tier 4 - Ruby)",
            "Devastated Lands (Zone 4)",
            "Rock_Gem_Ruby",
            48,
            36
    );

    private final int tier;
    private final String itemId;
    private final String displayName;
    private final String biomeName;
    private final String gemItemId;
    private final int maxRadius;
    private final int maxCameraHeight;

    CityCaneTier(
            int tier,
            String itemId,
            String displayName,
            String biomeName,
            String gemItemId,
            int maxRadius,
            int maxCameraHeight
    ) {
        this.tier = tier;
        this.itemId = itemId;
        this.displayName = displayName;
        this.biomeName = biomeName;
        this.gemItemId = gemItemId;
        this.maxRadius = maxRadius;
        this.maxCameraHeight = maxCameraHeight;
    }

    public int getTier() {
        return tier;
    }

    public String getItemId() {
        return itemId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getBiomeName() {
        return biomeName;
    }

    public String getGemItemId() {
        return gemItemId;
    }

    public int getMaxRadius() {
        return maxRadius;
    }

    public int getMaxCameraHeight() {
        return maxCameraHeight;
    }

    public static Optional<CityCaneTier> fromItemId(String itemId) {
        if (itemId == null || itemId.isBlank()) {
            return Optional.empty();
        }
        String normalized = itemId.trim().toLowerCase(Locale.ROOT);
        for (CityCaneTier value : values()) {
            if (value.itemId.toLowerCase(Locale.ROOT).equals(normalized)) {
                return Optional.of(value);
            }
        }
        return Optional.empty();
    }

    public static Optional<CityCaneTier> fromTierNumber(int tierNumber) {
        for (CityCaneTier value : values()) {
            if (value.tier == tierNumber) {
                return Optional.of(value);
            }
        }
        return Optional.empty();
    }

    public static boolean isCityCane(String itemId) {
        return fromItemId(itemId).isPresent();
    }
}
