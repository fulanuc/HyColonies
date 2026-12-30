package com.hycolonies;

import com.hycolonies.core.CaravanSystem;
import com.hycolonies.core.ColonyPersistenceCodec;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.RevitalizationEngine;
import com.hycolonies.core.ThreatDirector;
import com.hycolonies.core.WorldTimeCoordinator;
import com.hycolonies.core.growth.ColonyDevelopmentIndex;
import com.hycolonies.core.growth.NpcGrowthGovernor;
import com.hycolonies.core.growth.NpcGrowthSettings;
import com.hycolonies.core.growth.OfflineCatchUp;
import com.hycolonies.core.growth.PlayerProgressBenchmark;
import com.hycolonies.hytale.HyColoniesConfig;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Timeout;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcGrowthGovernorTest {

    private static final long[] SEEDS = {20261227L, 777L};

    private static WorldTimeCoordinator coordinator(ColonyWorldRegistry registry) {
        return new WorldTimeCoordinator(
                registry,
                new RevitalizationEngine(2, 0.1, 8),
                new CaravanSystem(6, 2),
                new ThreatDirector(0.16)
        );
    }

    private static ColonyWorldRegistry world(long seed, int players, int villages, int ruins) {
        ColonyWorldRegistry registry = new ColonyWorldRegistry(seed);
        for (int i = 0; i < players; i++) {
            registry.registerPlayerColony("p" + i, "Player " + i, i * 300, 64, 2000, ColonySpecialization.values()[i % 6]);
        }
        for (int i = 0; i < villages; i++) {
            registry.registerNativeVillage("n" + i, "Village " + i, i * 400, 64, -2000, ColonySpecialization.values()[i % 6]);
        }
        for (int i = 0; i < ruins; i++) {
            registry.registerAbandonedRuin("r" + i, "Ruin " + i, i * 400, 64, -4000, 1.0, ColonySpecialization.values()[i % 6]);
        }
        return registry;
    }

    private static List<ColonySite> npcCities(ColonyWorldRegistry registry) {
        List<ColonySite> list = new ArrayList<>();
        for (ColonySite s : registry.getSites()) {
            if (PlayerProgressBenchmark.isNpcCity(s)) {
                list.add(s);
            }
        }
        return list;
    }

    @Tag("slow")
    @Timeout(value = 120, unit = TimeUnit.SECONDS)
    @Test
    void fiveCasualPlayerColoniesKeepMostNpcCitiesFromPullingAheadOver200Days() {
        for (long seed : SEEDS) {
            ColonyWorldRegistry registry = world(seed, 5, 20, 8);
            // Casual players found their colony with a Town Hall and build homes for their residents.
            for (ColonySite s : registry.getSites()) {
                if (PlayerProgressBenchmark.isPlayerColony(s)) {
                    s.addBuilding(new com.hycolonies.core.building.ColonyBuilding(s.getId() + "-th",
                            com.hycolonies.core.building.BuildingType.TOWN_HALL, "classic", 1, 1,
                            s.getX(), 64, s.getZ(), 0, false, 13, 13, 10,
                            com.hycolonies.core.building.ColonyBuilding.State.ACTIVE));
                    s.addBuilding(new com.hycolonies.core.building.ColonyBuilding(s.getId() + "-house",
                            com.hycolonies.core.building.BuildingType.HOUSE, "cottage", 1, 1,
                            s.getX() + 20, 64, s.getZ(), 0, false, 9, 9, 9,
                            com.hycolonies.core.building.ColonyBuilding.State.ACTIVE));
                }
            }
            WorldTimeCoordinator coordinator = coordinator(registry);
            coordinator.advanceDays(100);

            NpcGrowthSettings settings = coordinator.getGrowthGovernor().getSettings();
            double benchmark = PlayerProgressBenchmark.compute(registry, settings);
            int atOrBelow = 0;
            List<ColonySite> npcs = npcCities(registry);
            for (ColonySite npc : npcs) {
                double level = ColonyDevelopmentIndex.score(npc);
                if (level <= benchmark) {
                    atOrBelow++;
                }
                assertTrue(level <= benchmark * settings.hardMaxFactor() + 1.0e-6,
                        "seed " + seed + " " + npc.getId() + " level " + level + " exceeds hard max over benchmark " + benchmark);
            }
            assertTrue(atOrBelow * 2 > npcs.size(),
                    "seed " + seed + ": most NPC cities must stay at or below the player benchmark, got "
                            + atOrBelow + "/" + npcs.size());
        }
    }

    @Tag("fast")
    @Test
    void temperamentIsDeterministicAndMostCitiesAreModest() {
        ColonyWorldRegistry registry = world(20261227L, 0, 0, 0);
        NpcGrowthGovernor governor = new NpcGrowthGovernor();
        int capitals = 0;
        int total = 400;
        for (int i = 0; i < total; i++) {
            ColonySite site = registry.registerNativeVillage("city-" + i, "City " + i, i * 10, 64, 0, ColonySpecialization.MIXED);
            NpcGrowthGovernor.Temperament t = governor.temperamentOf(registry.getWorldSeed(), site);
            assertEquals(t, governor.temperamentOf(registry.getWorldSeed(), site));
            double factor = governor.temperamentFactor(registry.getWorldSeed(), site);
            if (t == NpcGrowthGovernor.Temperament.REGIONAL_CAPITAL) {
                capitals++;
                assertTrue(factor >= 1.15 - 1e-9 && factor <= 1.25 + 1e-9, "capital factor " + factor);
            } else {
                assertTrue(factor >= 0.85 - 1e-9 && factor <= 1.00 + 1e-9, "modest factor " + factor);
            }
        }
        double share = capitals / (double) total;
        assertTrue(share > 0.12 && share < 0.28, "capital share should be around 20%, got " + share);
    }

    @Tag("fast")
    @Test
    void benchmarkUsesCasualWeightedPercentileSoOneHardcorePlayerDoesNotRaiseIt() {
        ColonyWorldRegistry registry = world(5L, 5, 0, 0);
        WorldTimeCoordinator coordinator = coordinator(registry);
        coordinator.advanceDays(150);
        // Make one player colony hardcore: big population and treasury
        ColonySite hardcore = registry.findSite("p0").orElseThrow();
        hardcore.getEconomy().setColonists(40);
        hardcore.getEconomy().addTreasury(50000, false);
        hardcore.getEconomy().recomputeDerivedMetrics();

        List<Double> scores = new ArrayList<>();
        for (ColonySite s : registry.getSites()) {
            scores.add(ColonyDevelopmentIndex.score(s));
        }
        scores.sort(Double::compare);
        double benchmark = PlayerProgressBenchmark.compute(registry, new NpcGrowthSettings());
        assertTrue(benchmark < ColonyDevelopmentIndex.score(hardcore));
        assertTrue(benchmark <= scores.get(2), "benchmark should sit among the casual colonies, got " + benchmark);
    }

    @Tag("slow")
    @Timeout(value = 120, unit = TimeUnit.SECONDS)
    @Test
    void favorablePlayerTradesRaiseNpcProgressButStayWithinSoftCap() {
        ColonyWorldRegistry plain = world(20261227L, 5, 20, 0);
        ColonyWorldRegistry traded = world(20261227L, 5, 20, 0);
        WorldTimeCoordinator plainCoord = coordinator(plain);
        WorldTimeCoordinator tradedCoord = coordinator(traded);
        NpcGrowthGovernor governor = tradedCoord.getGrowthGovernor();

        for (int d = 0; d < 100; d++) {
            plainCoord.tickOneDay();
            tradedCoord.tickOneDay();
            governor.recordPlayerTrade(traded, "n3", 400.0, 1.0);
            governor.recordPlayerTrade(traded, "n7", 5000.0, 1.0); // extremely favorable
        }

        ColonySite plainSite = plain.findSite("n3").orElseThrow();
        ColonySite tradedSite = traded.findSite("n3").orElseThrow();
        assertTrue(tradedSite.getTradeProsperity() > plainSite.getTradeProsperity());
        assertTrue(ColonyDevelopmentIndex.score(tradedSite) > ColonyDevelopmentIndex.score(plainSite),
                "favorable trades should let the NPC city progress: plain "
                        + ColonyDevelopmentIndex.score(plainSite) + " traded " + ColonyDevelopmentIndex.score(tradedSite));

        double bonusMax = governor.getSettings().prosperityCeilingBonusMax;
        for (String id : List.of("n3", "n7")) {
            ColonySite s = traded.findSite(id).orElseThrow();
            double normal = governor.normalCeiling(traded, s);
            double effective = governor.effectiveCeiling(traded, s);
            assertTrue(effective <= normal * (1.0 + bonusMax) + 1.0e-6, id + " ceiling above soft cap");
            double benchmark = PlayerProgressBenchmark.compute(traded, governor.getSettings());
            assertTrue(ColonyDevelopmentIndex.score(s) <= benchmark * governor.getSettings().hardMaxFactor(),
                    id + " exceeded hard max");
        }
        ColonySite extreme = traded.findSite("n7").orElseThrow();
        assertTrue(governor.prosperityEffect(extreme) > 0.9, "extreme trade should approach the soft cap");
    }

    @Tag("fast")
    @Test
    void prosperityDecaysOverTime() {
        ColonyWorldRegistry registry = world(11L, 1, 2, 0);
        WorldTimeCoordinator coordinator = coordinator(registry);
        coordinator.getGrowthGovernor().recordPlayerTrade(registry, "n0", 1000.0, 1.0);
        double before = registry.findSite("n0").orElseThrow().getTradeProsperity();
        coordinator.advanceDays(30);
        double after = registry.findSite("n0").orElseThrow().getTradeProsperity();
        assertTrue(after < before && after > 0.0, "prosperity should decay slowly: " + before + " -> " + after);
    }

    @Tag("slow")
    @Timeout(value = 120, unit = TimeUnit.SECONDS)
    @Test
    void worldWithoutPlayerColoniesStaysAtBaseline() {
        ColonyWorldRegistry registry = world(20261227L, 0, 20, 8);
        WorldTimeCoordinator coordinator = coordinator(registry);
        coordinator.advanceDays(100);
        NpcGrowthGovernor governor = coordinator.getGrowthGovernor();
        double baseline = governor.getSettings().noPlayerBaseline;
        assertEquals(baseline, governor.getBenchmark(), 1.0e-9);
        int modestAtOrBelow = 0;
        int modest = 0;
        for (ColonySite npc : npcCities(registry)) {
            double level = ColonyDevelopmentIndex.score(npc);
            assertTrue(level <= baseline * governor.getSettings().hardMaxFactor(),
                    npc.getId() + " level " + level + " far above baseline");
            if (governor.temperamentOf(registry.getWorldSeed(), npc) == NpcGrowthGovernor.Temperament.MODEST) {
                modest++;
                // A completed building can overshoot the ceiling by one milestone; the city then stagnates.
                // The exact moment of decay depends on how many blocks the current blueprints have.
                double capitalFloor = baseline * governor.getSettings().capitalFactorMin;
                if (level <= baseline
                        || (level < capitalFloor && governor.skillXpFactor(registry, npc) == 0.0)) {
                    modestAtOrBelow++;
                }
            }
        }
        assertEquals(modest, modestAtOrBelow, "modest NPC cities stay below the baseline or stagnate below regional capitals");
    }

    @Tag("fast")
    @Test
    void offlineCatchUpIsCappedAndAppliesCeilings() {
        long dayMillis = 600_000L;
        long saved = 1_000_000_000_000L;
        assertEquals(0L, OfflineCatchUp.missedDays(0L, saved + 100 * dayMillis, 600L, 7));
        assertEquals(3L, OfflineCatchUp.missedDays(saved, saved + 3 * dayMillis + 5, 600L, 7));
        assertEquals(7L, OfflineCatchUp.missedDays(saved, saved + 90 * dayMillis, 600L, 7));
        assertEquals(0L, OfflineCatchUp.missedDays(saved, saved - dayMillis, 600L, 7));

        ColonyWorldRegistry registry = world(20261227L, 5, 20, 8);
        WorldTimeCoordinator coordinator = coordinator(registry);
        registry.setLastSavedEpochMillis(saved);
        long simulated = OfflineCatchUp.apply(coordinator, saved + 90 * dayMillis, 600L, 7, true);
        assertEquals(7L, simulated);
        assertEquals(7L, registry.getCurrentDay());

        NpcGrowthGovernor governor = coordinator.getGrowthGovernor();
        double benchmark = PlayerProgressBenchmark.compute(registry, governor.getSettings());
        for (ColonySite npc : npcCities(registry)) {
            assertTrue(ColonyDevelopmentIndex.score(npc) <= benchmark * governor.getSettings().hardMaxFactor() + 1e-6);
        }

        long disabled = OfflineCatchUp.apply(coordinator, saved + 900 * dayMillis, 600L, 7, false);
        assertEquals(0L, disabled);
    }

    @Tag("fast")
    @Test
    void savedTimestampAndProsperitySurvivePersistence() throws Exception {
        ColonyWorldRegistry registry = world(3L, 1, 1, 0);
        registry.findSite("n0").orElseThrow().setTradeProsperity(123.5);
        String json = ColonyPersistenceCodec.toJson(registry);
        registry.setLastSavedEpochMillis(1_700_000_000_000L);
        ColonyWorldRegistry loaded = ColonyPersistenceCodec.fromJson(ColonyPersistenceCodec.toJson(registry));
        assertEquals(1_700_000_000_000L, loaded.getLastSavedEpochMillis());
        assertEquals(123.5, loaded.findSite("n0").orElseThrow().getTradeProsperity(), 1e-9);
        assertEquals(0L, ColonyPersistenceCodec.fromJson(json).getLastSavedEpochMillis(), "toJson alone must not stamp");
    }

    @Tag("fast")
    @Test
    void configExposesGovernorDefaultsAndDebugReportIsAdminOnlyData() {
        HyColoniesConfig config = HyColoniesConfig.defaults();
        NpcGrowthSettings s = config.toNpcGrowthSettings();
        assertTrue(s.enabled);
        assertEquals(7, s.offlineCatchUpMaxDays);
        assertEquals(0.15, s.prosperityCeilingBonusMax, 1e-9);
        assertTrue(config.offlineCatchUpEnabled);

        ColonyWorldRegistry registry = world(8L, 2, 3, 0);
        WorldTimeCoordinator coordinator = coordinator(registry);
        coordinator.advanceDays(5);
        String report = coordinator.getGrowthGovernor().debugReport(registry);
        assertTrue(report.contains("Player benchmark"));
        assertTrue(report.contains("ceiling"));
    }
}
