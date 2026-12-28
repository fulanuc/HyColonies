package com.hycolonies.core;

/**
 * Economic specialization of a living colony.
 */
public enum ColonySpecialization {
    FARMING(Commodity.FOOD, Commodity.CRAFTED_GOODS, 1.85, 0.90, 0.85, 0.70, 0.80),
    MINING(Commodity.ORE, Commodity.FOOD, 0.75, 0.85, 1.45, 1.95, 0.85),
    LOGGING(Commodity.TIMBER, Commodity.ORE, 0.90, 1.90, 0.90, 0.75, 0.90),
    SMITHING(Commodity.CRAFTED_GOODS, Commodity.ORE, 0.80, 0.95, 1.00, 0.85, 1.90),
    TRADE_HUB(Commodity.CRAFTED_GOODS, Commodity.FOOD, 1.05, 1.05, 1.05, 1.05, 1.25),
    MIXED(Commodity.FOOD, Commodity.ORE, 1.15, 1.10, 1.10, 1.00, 1.00);

    private final Commodity primaryExport;
    private final Commodity primaryNeed;
    private final double foodMult;
    private final double timberMult;
    private final double stoneMult;
    private final double oreMult;
    private final double craftedMult;

    ColonySpecialization(
            Commodity primaryExport,
            Commodity primaryNeed,
            double foodMult,
            double timberMult,
            double stoneMult,
            double oreMult,
            double craftedMult
    ) {
        this.primaryExport = primaryExport;
        this.primaryNeed = primaryNeed;
        this.foodMult = foodMult;
        this.timberMult = timberMult;
        this.stoneMult = stoneMult;
        this.oreMult = oreMult;
        this.craftedMult = craftedMult;
    }

    public Commodity getPrimaryExport() {
        return primaryExport;
    }

    public Commodity getPrimaryNeed() {
        return primaryNeed;
    }

    public double multiplierFor(Commodity commodity) {
        return switch (commodity) {
            case FOOD -> foodMult;
            case TIMBER -> timberMult;
            case STONE -> stoneMult;
            case ORE -> oreMult;
            case CRAFTED_GOODS -> craftedMult;
        };
    }

    public static ColonySpecialization parseOrDefault(String raw, ColonySpecialization fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return ColonySpecialization.valueOf(raw.trim().toUpperCase().replace('-', '_'));
        } catch (IllegalArgumentException ignored) {
            return fallback;
        }
    }
}
