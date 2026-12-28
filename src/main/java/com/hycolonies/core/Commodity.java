package com.hycolonies.core;

/**
 * Regional tradeable commodities tracked in colony stockpiles.
 */
public enum Commodity {
    FOOD(4.0, 120.0),
    TIMBER(3.5, 110.0),
    STONE(3.0, 100.0),
    ORE(7.5, 70.0),
    CRAFTED_GOODS(12.0, 55.0);

    private final double basePrice;
    private final double targetStock;

    Commodity(double basePrice, double targetStock) {
        this.basePrice = basePrice;
        this.targetStock = targetStock;
    }

    public double getBasePrice() {
        return basePrice;
    }

    public double getTargetStock() {
        return targetStock;
    }

    /**
     * Computes a bounded scarcity multiplier based on current stock vs. target stock.
     * Low stock increases price up to 2.2x; abundant stock lowers price down to 0.55x.
     */
    public double computePrice(double currentStock) {
        double safeStock = Math.max(0.0, currentStock);
        double ratio = (targetStock + 15.0) / (safeStock + 15.0);
        double clamped = Math.max(0.55, Math.min(2.20, ratio));
        return Math.round(basePrice * clamped * 100.0) / 100.0;
    }
}
