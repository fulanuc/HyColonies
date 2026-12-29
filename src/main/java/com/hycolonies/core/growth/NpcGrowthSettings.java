package com.hycolonies.core.growth;

/**
 * Tunable parameters of the hidden NPC-city growth governor. Plain data so the core stays
 * independent from the Hytale config layer; {@code HyColoniesConfig} copies its values here.
 */
public class NpcGrowthSettings {

    public boolean enabled = true;

    /** Development level used as the benchmark when the world has no player colonies yet. */
    public double noPlayerBaseline = 64.0;
    /** Percentile of player-colony development used as benchmark (0.5 = median; lower = more casual-weighted). */
    public double benchmarkPercentile = 0.40;

    /** Share of NPC cities that are "regional capitals" allowed slightly above the benchmark. */
    public double capitalShare = 0.20;
    public double modestFactorMin = 0.85;
    public double modestFactorMax = 1.00;
    public double capitalFactorMin = 1.15;
    public double capitalFactorMax = 1.25;

    /** Organic (non-trade) growth speed of NPC cities while below their ceiling, relative to players. */
    public double organicGrowthRate = 0.35;
    /** Extra growth speed granted by full trade prosperity (scaled by prosperity 0..1). */
    public double prosperityGrowthBoost = 0.65;
    /** Maximum ceiling raise from trade prosperity (fraction of the normal ceiling). */
    public double prosperityCeilingBonusMax = 0.15;
    /** Prosperity (HyCoins-equivalent) at which half of the prosperity effects are reached. */
    public double prosperityHalfPoint = 6000.0;
    /** Fraction of prosperity lost per in-game day. */
    public double prosperityDecayPerDay = 0.03;
    /** Weight of goods an NPC city receives from a player colony in its prosperity. */
    public double receivedGoodsWeight = 0.5;

    /** Fraction of daily treasury gains kept while stagnant. */
    public double stagnantTreasuryGainFactor = 0.10;
    /** Fraction of daily stockpile gains kept while stagnant. */
    public double stagnantStockGainFactor = 0.15;
    /** Daily colonist XP multiplier while stagnant. */
    public double stagnantSkillXpFactor = 0.0;

    /** Maximum in-game days simulated for real time elapsed while the server was offline. */
    public int offlineCatchUpMaxDays = 7;

    public NpcGrowthSettings copy() {
        NpcGrowthSettings c = new NpcGrowthSettings();
        c.enabled = enabled;
        c.noPlayerBaseline = noPlayerBaseline;
        c.benchmarkPercentile = benchmarkPercentile;
        c.capitalShare = capitalShare;
        c.modestFactorMin = modestFactorMin;
        c.modestFactorMax = modestFactorMax;
        c.capitalFactorMin = capitalFactorMin;
        c.capitalFactorMax = capitalFactorMax;
        c.organicGrowthRate = organicGrowthRate;
        c.prosperityGrowthBoost = prosperityGrowthBoost;
        c.prosperityCeilingBonusMax = prosperityCeilingBonusMax;
        c.prosperityHalfPoint = prosperityHalfPoint;
        c.prosperityDecayPerDay = prosperityDecayPerDay;
        c.receivedGoodsWeight = receivedGoodsWeight;
        c.stagnantTreasuryGainFactor = stagnantTreasuryGainFactor;
        c.stagnantStockGainFactor = stagnantStockGainFactor;
        c.stagnantSkillXpFactor = stagnantSkillXpFactor;
        c.offlineCatchUpMaxDays = offlineCatchUpMaxDays;
        return c;
    }

    public void normalize() {
        noPlayerBaseline = clamp(noPlayerBaseline, 1.0, 100.0);
        benchmarkPercentile = clamp(benchmarkPercentile, 0.0, 1.0);
        capitalShare = clamp(capitalShare, 0.0, 1.0);
        modestFactorMin = clamp(modestFactorMin, 0.1, 2.0);
        modestFactorMax = clamp(modestFactorMax, modestFactorMin, 2.0);
        capitalFactorMin = clamp(capitalFactorMin, 0.1, 3.0);
        capitalFactorMax = clamp(capitalFactorMax, capitalFactorMin, 3.0);
        organicGrowthRate = clamp(organicGrowthRate, 0.0, 1.0);
        prosperityGrowthBoost = clamp(prosperityGrowthBoost, 0.0, 2.0);
        prosperityCeilingBonusMax = clamp(prosperityCeilingBonusMax, 0.0, 0.5);
        prosperityHalfPoint = Math.max(1.0, prosperityHalfPoint);
        prosperityDecayPerDay = clamp(prosperityDecayPerDay, 0.0, 1.0);
        receivedGoodsWeight = clamp(receivedGoodsWeight, 0.0, 2.0);
        stagnantTreasuryGainFactor = clamp(stagnantTreasuryGainFactor, 0.0, 1.0);
        stagnantStockGainFactor = clamp(stagnantStockGainFactor, 0.0, 1.0);
        stagnantSkillXpFactor = clamp(stagnantSkillXpFactor, 0.0, 1.0);
        offlineCatchUpMaxDays = Math.max(0, Math.min(365, offlineCatchUpMaxDays));
    }

    /** Highest possible ceiling multiplier including prosperity, for any temperament. */
    public double hardMaxFactor() {
        return Math.max(modestFactorMax, capitalFactorMax) * (1.0 + prosperityCeilingBonusMax);
    }

    private static double clamp(double v, double lo, double hi) {
        if (Double.isNaN(v)) {
            return lo;
        }
        return Math.max(lo, Math.min(hi, v));
    }
}
