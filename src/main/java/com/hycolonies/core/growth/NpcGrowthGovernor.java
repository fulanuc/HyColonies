package com.hycolonies.core.growth;

import com.hycolonies.core.ColonyEconomyState;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonyStage;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.Commodity;
import com.hycolonies.core.DeterministicRandom;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.colonist.ColonistRecord;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Hidden governor that keeps NPC cities anchored to the players' progress.
 *
 * <ul>
 *   <li>Each NPC city gets a deterministic temperament (world seed + site id): most are modest
 *       (ceiling 0.85..1.0x benchmark), a minority are regional capitals (1.15..1.25x).</li>
 *   <li>Below its ceiling an NPC city grows slowly; at/above it stagnates (no population growth,
 *       no stage/era advance, no house/work-building upgrades, economy settles to maintenance).</li>
 *   <li>Trade with player colonies builds prosperity, which speeds growth and raises the ceiling
 *       slightly with diminishing returns (soft cap), and decays over time.</li>
 * </ul>
 * Nothing here is shown to players.
 */
public class NpcGrowthGovernor {

    private static final long TEMPERAMENT_SALT = 0x2B7E151628AED2A6L;
    private static final double EPSILON = 1.0e-6;

    /** Temperament of an NPC city. */
    public enum Temperament {
        MODEST,
        REGIONAL_CAPITAL
    }

    /** Snapshot of economy values taken before the daily economy runs. */
    public record EconomySnapshot(double treasury, Map<Commodity, Double> stocks) {
    }

    private NpcGrowthSettings settings;
    private double benchmark;
    private boolean benchmarkComputed;
    private final Map<String, EconomySnapshot> dayStart = new java.util.HashMap<>();
    private final Map<String, Boolean> stagnantAtDayStart = new java.util.HashMap<>();

    public NpcGrowthGovernor() {
        this(new NpcGrowthSettings());
    }

    public NpcGrowthGovernor(NpcGrowthSettings settings) {
        this.settings = settings != null ? settings : new NpcGrowthSettings();
        this.settings.normalize();
    }

    public NpcGrowthSettings getSettings() {
        return settings;
    }

    public void setSettings(NpcGrowthSettings settings) {
        this.settings = settings != null ? settings : new NpcGrowthSettings();
        this.settings.normalize();
    }

    public boolean isEnabled() {
        return settings.enabled;
    }

    public double getBenchmark() {
        return benchmark;
    }

    // ------------------------------------------------------------------ daily lifecycle

    /** Called once at the start of each simulated day, before sites are ticked. */
    public void beginDay(ColonyWorldRegistry registry) {
        benchmark = PlayerProgressBenchmark.compute(registry, settings);
        benchmarkComputed = true;
        if (!settings.enabled) {
            return;
        }
        dayStart.clear();
        stagnantAtDayStart.clear();
        for (ColonySite site : registry.getSites()) {
            if (PlayerProgressBenchmark.isNpcCity(site)) {
                dayStart.put(site.getId(), snapshot(site));
                stagnantAtDayStart.put(site.getId(), isStagnant(registry, site));
                double p = site.getTradeProsperity();
                if (p > 0.0) {
                    site.setTradeProsperity(p * (1.0 - settings.prosperityDecayPerDay));
                }
            }
        }
    }

    private void ensureBenchmark(ColonyWorldRegistry registry) {
        if (!benchmarkComputed) {
            benchmark = PlayerProgressBenchmark.compute(registry, settings);
            benchmarkComputed = true;
        }
    }

    private boolean governed(ColonySite site) {
        return settings.enabled && PlayerProgressBenchmark.isNpcCity(site);
    }

    // ------------------------------------------------------------------ temperament & ceilings

    private double temperamentRoll(long worldSeed, ColonySite site) {
        long hash = DeterministicRandom.seedForEvent(worldSeed, 0L, site.getId(), TEMPERAMENT_SALT);
        return DeterministicRandom.unitDouble(hash);
    }

    public Temperament temperamentOf(long worldSeed, ColonySite site) {
        return temperamentRoll(worldSeed, site) < settings.capitalShare
                ? Temperament.REGIONAL_CAPITAL
                : Temperament.MODEST;
    }

    public double temperamentFactor(long worldSeed, ColonySite site) {
        double roll = temperamentRoll(worldSeed, site);
        double share = settings.capitalShare;
        if (roll < share) {
            double t = share <= 0.0 ? 0.0 : roll / share;
            return lerp(settings.capitalFactorMin, settings.capitalFactorMax, t);
        }
        double t = share >= 1.0 ? 0.0 : (roll - share) / (1.0 - share);
        return lerp(settings.modestFactorMin, settings.modestFactorMax, t);
    }

    /** Prosperity effect in 0..1 with diminishing returns. */
    public double prosperityEffect(ColonySite site) {
        double p = Math.max(0.0, site.getTradeProsperity());
        return p / (p + settings.prosperityHalfPoint);
    }

    public double normalCeiling(ColonyWorldRegistry registry, ColonySite site) {
        ensureBenchmark(registry);
        return benchmark * temperamentFactor(registry.getWorldSeed(), site);
    }

    public double effectiveCeiling(ColonyWorldRegistry registry, ColonySite site) {
        double bonus = settings.prosperityCeilingBonusMax * prosperityEffect(site);
        return normalCeiling(registry, site) * (1.0 + bonus);
    }

    public boolean isStagnant(ColonyWorldRegistry registry, ColonySite site) {
        if (!governed(site)) {
            return false;
        }
        return ColonyDevelopmentIndex.score(site) >= effectiveCeiling(registry, site) - EPSILON;
    }

    // ------------------------------------------------------------------ stage / era advancement

    /**
     * Whether the revitalization engine may run its daily progress for this site today. NPC cities
     * below their ceiling advance slowly (organic rate); at/above the ceiling they hold.
     */
    public boolean allowStageTick(ColonyWorldRegistry registry, ColonySite site, long day) {
        if (!governed(site)) {
            return true;
        }
        ColonyStage stage = site.getStage();
        if (stage == ColonyStage.DORMANT_RUIN || stage == ColonyStage.THRIVING_COLONY) {
            return true;
        }
        // Revival stages advance at the normal pace while below the ceiling; the ceiling itself is
        // enforced by allowStageAdvance (and stagnation) so an NPC city never passes the players' era.
        return !isStagnant(registry, site);
    }

    /**
     * Whether the site may complete its current revival stage and move to the next one. Refused when
     * the projected level after the milestone would exceed the city's effective ceiling, so an NPC
     * city never jumps past the players' era/building level.
     */
    public boolean allowStageAdvance(ColonyWorldRegistry registry, ColonySite site) {
        if (!governed(site)) {
            return true;
        }
        ColonyStage stage = site.getStage();
        if (!stage.isReviving()) {
            return true;
        }
        double ceiling = effectiveCeiling(registry, site);
        if (ColonyDevelopmentIndex.score(site) >= ceiling - EPSILON) {
            return false;
        }
        ColonyStage next = stage.nextRevivalStage();
        if (next == stage) {
            return true;
        }
        double projected = projectedLevelAfterStage(site, next);
        if (projected <= ceiling + EPSILON) {
            return true;
        }
        // Revival up to a plain thriving town is the level NPC villages start at, so it is always
        // reachable; once thriving, the temperament ceiling holds population, buildings and skills.
        // Revival stages beyond THRIVING_COLONY (future eras) must fit under the ceiling/benchmark.
        return next == ColonyStage.THRIVING_COLONY
                || projected <= Math.max(ceiling, benchmark) + EPSILON;
    }

    /** Estimates the development level if the site moved to {@code next} (milestone rewards included). */
    static double projectedLevelAfterStage(ColonySite site, ColonyStage next) {
        double current = ColonyDevelopmentIndex.score(site);
        double stageDelta = ColonyDevelopmentIndex.STAGE_WEIGHT
                * (ColonyDevelopmentIndex.stageProgress(next) - ColonyDevelopmentIndex.stageProgress(site.getStage()));
        int curHousing = ColonyDevelopmentIndex.stageHousingLevel(site.getStage());
        int curWork = ColonyDevelopmentIndex.stageWorkBuildingLevel(site.getStage());
        int nextHousing = ColonyDevelopmentIndex.stageHousingLevel(next);
        int nextWork = ColonyDevelopmentIndex.stageWorkBuildingLevel(next);
        double buildingDelta = ColonyDevelopmentIndex.BUILDING_WEIGHT
                * (((nextHousing - curHousing) + (nextWork - curWork)) / 2.0) / 5.0;
        int minPop = switch (next) {
            case PIONEERS_ARRIVED -> 4;
            case REBUILDING_HALL -> 6;
            case BUILDING_WORKSHOPS -> 10;
            case ESTABLISHING_WAREHOUSE -> 13;
            case THRIVING_COLONY -> 16;
            default -> 0;
        };
        int pop = site.getEconomy().getTotalPopulation();
        int arrivals = Math.min(Math.max(0, minPop - pop), com.hycolonies.core.housing.PopulationCap.availableArrivals(site));
        double popDelta = ColonyDevelopmentIndex.POPULATION_WEIGHT * com.hycolonies.core.housing.PopulationCap.ratio(site, arrivals);
        return current + Math.max(0.0, stageDelta) + Math.max(0.0, buildingDelta) + popDelta;
    }

    // ------------------------------------------------------------------ population & buildings

    /**
     * Hidden NPC building-upgrade gate: refuses upgrades for NPC cities that are stagnant
     * or whose next building level would breach their cap.
     */
    public boolean canUpgradeNpcBuilding(
            ColonyWorldRegistry registry,
            ColonySite site,
            BuildingType type,
            int nextLevel
    ) {
        if (!governed(site)) {
            return true;
        }
        if (isStagnant(registry, site)) {
            return false;
        }
        if (type != null && type.isResidential() && site.getNpcHousingLevelCap() > 0
                && nextLevel > site.getNpcHousingLevelCap()) {
            return false;
        }
        if (type != null && type.isWorkBuilding() && site.getNpcWorkBuildingLevelCap() > 0
                && nextLevel > site.getNpcWorkBuildingLevelCap()) {
            return false;
        }
        return true;
    }

    public boolean allowPopulationGrowth(ColonyWorldRegistry registry, ColonySite site, long day) {
        if (!com.hycolonies.core.housing.PopulationCap.canArrive(site)) {
            return false;
        }
        if (!governed(site)) {
            return true;
        }
        if (isStagnant(registry, site)) {
            return false;
        }
        return paceAllows(site, day, growthRate(site));
    }

    /**
     * Called before the site's daily tick: while stagnant, pins the house/work-building cap to the
     * levels the city had before today (or its current levels if never recorded).
     */
    public void prepareBuildingCap(ColonyWorldRegistry registry, ColonySite site) {
        if (!governed(site)) {
            return;
        }
        if (site.getNpcHousingLevelCap() < 0 || !isStagnant(registry, site)) {
            rememberBuildingLevels(site);
        }
    }

    /** Called after population/roster sync: prevents house and work-building upgrades while stagnant. */
    public void enforceBuildingCap(ColonyWorldRegistry registry, ColonySite site) {
        if (!governed(site) || !isStagnant(registry, site)) {
            if (governed(site)) {
                rememberBuildingLevels(site);
            }
            return;
        }
        int housingCap = site.getNpcHousingLevelCap();
        int workCap = site.getNpcWorkBuildingLevelCap();
        for (ColonistRecord c : site.getColonists()) {
            if (c == null) {
                continue;
            }
            if (housingCap >= 0 && c.getHousingLevel() > housingCap) {
                c.setHousingLevel(housingCap);
            }
            if (workCap >= 0 && c.getWorkBuildingLevel() > workCap) {
                c.setWorkBuildingLevel(workCap);
            }
        }
        rememberBuildingLevels(site);
    }

    private void rememberBuildingLevels(ColonySite site) {
        int maxH = -1;
        int maxW = -1;
        for (ColonistRecord c : site.getColonists()) {
            if (c == null) {
                continue;
            }
            maxH = Math.max(maxH, c.getHousingLevel());
            maxW = Math.max(maxW, c.getWorkBuildingLevel());
        }
        if (maxH >= 0) {
            site.setNpcHousingLevelCap(maxH);
            site.setNpcWorkBuildingLevelCap(maxW);
        }
    }

    public double skillXpFactor(ColonyWorldRegistry registry, ColonySite site) {
        if (!governed(site)) {
            return 1.0;
        }
        if (isStagnant(registry, site)) {
            return settings.stagnantSkillXpFactor;
        }
        return Math.min(1.0, growthRate(site) + 0.25);
    }

    private double growthRate(ColonySite site) {
        return Math.min(1.0, settings.organicGrowthRate + settings.prosperityGrowthBoost * prosperityEffect(site));
    }

    /** Deterministic fractional pacing: returns true on roughly {@code rate} of days. */
    private boolean paceAllows(ColonySite site, long day, double rate) {
        if (rate >= 1.0) {
            return true;
        }
        if (rate <= 0.0) {
            return false;
        }
        double before = Math.floor((day - 1) * rate + phase(site));
        double after = Math.floor(day * rate + phase(site));
        return after > before;
    }

    private double phase(ColonySite site) {
        long h = DeterministicRandom.seedForEvent(0L, 0L, site.getId(), TEMPERAMENT_SALT ^ 0x5555L);
        return DeterministicRandom.unitDouble(h);
    }

    // ------------------------------------------------------------------ economy maintenance

    public EconomySnapshot snapshot(ColonySite site) {
        ColonyEconomyState eco = site.getEconomy();
        EnumMap<Commodity, Double> stocks = new EnumMap<>(Commodity.class);
        for (Commodity c : Commodity.values()) {
            stocks.put(c, eco.getStock(c));
        }
        return new EconomySnapshot(eco.getTreasuryHyCoins(), stocks);
    }

    /**
     * End of day, after caravans and threats: NPC cities that were stagnant at the start of the day
     * keep only a small share of the day's treasury/stock gains (maintenance mode).
     */
    public void endDay(ColonyWorldRegistry registry) {
        if (!settings.enabled) {
            return;
        }
        for (ColonySite site : registry.getSites()) {
            if (!PlayerProgressBenchmark.isNpcCity(site)) {
                continue;
            }
            EconomySnapshot before = dayStart.get(site.getId());
            boolean stagnant = Boolean.TRUE.equals(stagnantAtDayStart.get(site.getId())) || isStagnant(registry, site);
            if (before != null && stagnant) {
                dampGains(site, before);
            }
        }
    }

    private void dampGains(ColonySite site, EconomySnapshot before) {
        ColonyEconomyState eco = site.getEconomy();
        double treasuryGain = eco.getTreasuryHyCoins() - before.treasury();
        if (treasuryGain > 0.0) {
            eco.addTreasury(-treasuryGain * (1.0 - settings.stagnantTreasuryGainFactor), true);
        }
        for (Commodity c : Commodity.values()) {
            double gain = eco.getStock(c) - before.stocks().getOrDefault(c, 0.0);
            if (gain > 0.0) {
                eco.addStock(c, -gain * (1.0 - settings.stagnantStockGainFactor), true);
            }
        }
        eco.recomputeDerivedMetrics();
    }

    /** After the daily economy: damp treasury/stock gains of stagnant NPC cities (maintenance mode). */
    public void settleEconomy(ColonyWorldRegistry registry, ColonySite site, EconomySnapshot before) {
        if (!governed(site) || before == null || !isStagnant(registry, site)) {
            return;
        }
        ColonyEconomyState eco = site.getEconomy();
        double treasuryGain = eco.getTreasuryHyCoins() - before.treasury();
        if (treasuryGain > 0.0) {
            eco.addTreasury(-treasuryGain * (1.0 - settings.stagnantTreasuryGainFactor), true);
        }
        for (Commodity c : Commodity.values()) {
            double gain = eco.getStock(c) - before.stocks().getOrDefault(c, 0.0);
            if (gain > 0.0) {
                eco.addStock(c, -gain * (1.0 - settings.stagnantStockGainFactor), true);
            }
        }
        eco.recomputeDerivedMetrics();
    }

    // ------------------------------------------------------------------ trade prosperity

    /**
     * Records a trade between a player and an NPC city.
     *
     * @param valueHyCoins value of the trade in HyCoins
     * @param favorability -1..1, positive when the trade was favorable to the NPC city
     */
    public void recordPlayerTrade(ColonyWorldRegistry registry, String npcSiteId, double valueHyCoins, double favorability) {
        ColonySite site = registry.findSite(npcSiteId).orElse(null);
        if (site == null || !PlayerProgressBenchmark.isNpcCity(site)) {
            return;
        }
        double fav = Math.max(-1.0, Math.min(1.0, favorability));
        double delta = Math.max(0.0, valueHyCoins) * fav;
        site.setTradeProsperity(site.getTradeProsperity() + delta);
    }

    /**
     * Hook for delivered caravans: counts trade between a player colony and an NPC city.
     * The NPC seller gains the sale profit; the NPC buyer gains a weighted share of the goods value.
     */
    public void onCaravanDelivered(ColonyWorldRegistry registry, ColonySite origin, ColonySite dest,
                                   double grossValue, double originProfit) {
        if (!settings.enabled || origin == null || dest == null) {
            return;
        }
        boolean originPlayer = PlayerProgressBenchmark.isPlayerColony(origin);
        boolean destPlayer = PlayerProgressBenchmark.isPlayerColony(dest);
        if (originPlayer == destPlayer) {
            return;
        }
        if (destPlayer) {
            // NPC sold to a player colony: favorable for the NPC.
            recordPlayerTrade(registry, origin.getId(), originProfit, 1.0);
        } else {
            // Player colony sold goods to the NPC city.
            recordPlayerTrade(registry, dest.getId(), grossValue * settings.receivedGoodsWeight, 1.0);
        }
    }

    // ------------------------------------------------------------------ debug (admin only)

    public String debugReport(ColonyWorldRegistry registry) {
        ensureBenchmark(registry);
        benchmark = PlayerProgressBenchmark.compute(registry, settings);
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.US,
                "[HyColonies debug] NPC growth governor: %s | Day %d | Player benchmark: %.2f | Hard max factor: %.3f",
                settings.enabled ? "enabled" : "disabled", registry.getCurrentDay(), benchmark, settings.hardMaxFactor()));
        for (ColonySite site : registry.getSites()) {
            if (!PlayerProgressBenchmark.isNpcCity(site)) {
                sb.append(String.format(Locale.US, "%n - %s [player] level %.2f", site.getId(), ColonyDevelopmentIndex.score(site)));
                continue;
            }
            sb.append(String.format(Locale.US,
                    "%n - %s [npc/%s] %s level %.2f | factor %.3f | ceiling %.2f (normal %.2f) | prosperity %.1f | %s",
                    site.getId(),
                    site.getOriginType(),
                    temperamentOf(registry.getWorldSeed(), site),
                    ColonyDevelopmentIndex.score(site),
                    temperamentFactor(registry.getWorldSeed(), site),
                    effectiveCeiling(registry, site),
                    normalCeiling(registry, site),
                    site.getTradeProsperity(),
                    isStagnant(registry, site) ? "stagnant" : "growing"));
        }
        return sb.toString();
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * Math.max(0.0, Math.min(1.0, t));
    }
}
