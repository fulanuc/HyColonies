package com.hycolonies.hytale;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import com.hycolonies.core.growth.NpcGrowthSettings;

/**
 * JSON-backed server configuration for HyColonies.
 */
public class HyColoniesConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public long worldSeed = 20261227L;
    public double ruinRevitalizationChance = 0.30;
    public double revivalFailureChance = 0.18;
    public int failureCooldownDays = 10;
    public int stageDurationDays = 2;
    public int maxCaravansPerDay = 6;
    public int caravanBaseTravelDays = 3;
    public double threatBaseChance = 0.16;
    public long realSecondsPerGameDay = 600L;
    public int autoSaveIntervalDays = 1;
    public boolean autoBootstrapSampleSites = false;
    // Maximum population per colony; the effective cap is also limited by beds and the Town Hall.
    public int maxPopulationPerColony = 250;

    // Physical & visual layer settings
    public double proximityRadius = 120.0;
    public double npcDespawnRadius = 150.0;
    public int maxVisibleNpcsPerColony = 10;
    public double discoveryMinSpacing = 240.0;
    public long proximityPollIntervalSeconds = 5L;
    public boolean enablePhysicalBuilding = true;
    public boolean enableLiveNpcs = true;
    public boolean enableAutoDiscovery = true;

    // Physical Builder night-work rules (no mandatory sleep; works at night if site is lit)
    public boolean builderWorksAtNightWithLight = true;
    public int builderMinLightLevel = 6;

    // Builder pace (MineColonies-style: one block at a time, delay scaled by Adaptability/Athletics).
    // 60 s/block => a Town Hall (~84-100 blocks) takes roughly 8 in-game days of 600 s.
    public double builderSecondsPerBlock = 60.0;
    public boolean builderSkillScaling = true;
    public double debugBuildSpeedMultiplier = 1.0;
    // false: Builder keeps working at night on everything. true: non-Town-Hall work needs light at night.
    public boolean builderNightRequiresLight = false;

    // Night campfire gathering rules (non-working colonists gather and sit around campfire)
    public boolean nightGatheringEnabled = true;
    public double nightGatheringRingSpacing = 1.8;
    public int nightGatheringMaxRings = 4;

    // Native NPC walking (role HyColonies_Colonist: Leash sensor + Seek with native pathfinder)
    public boolean useNativePathfinding = true;
    public double nativePathStuckSeconds = 12.0;
    public double nativePathRetrySeconds = 30.0;
    public double nativePathLookaheadBlocks = 24.0;

    // MineColonies-style road preference (own weighted route, fed to the native pathfinder as waypoints)
    public boolean preferRoads = true;
    public double roadCostMultiplier = 0.4;
    public double grassCostMultiplier = 3.0;
    public double cropCostMultiplier = 12.0;
    public int roadSearchRadius = 72;
    public java.util.List<String> roadBlockIds = new java.util.ArrayList<>();

    // Phase 1 Logistics Core (Async Request System, Couriers, Colonist Inventory, Bubbles)
    public boolean builderUsesRequestSystem = true;
    public int courierDeliveriesPerDayBase = 2;
    public int colonistInventorySlots = 18;
    public boolean requestBubblesEnabled = true;

    // Town Hall permissions (UUID ranks) and colony event log (Registro de eventos)
    public boolean permissionsEnabled = true;
    public int eventLogMaxEntries = 500;

    // Bird's-eye placement & anti-exploit settings
    public boolean allowBirdEyePlacement = true;
    public boolean requireCityCane = true;
    public int birdEyeCombatCooldownSeconds = 15;
    public int birdEyeActivationCooldownSeconds = 15;
    public int birdEyeCeilingClearance = 2;

    // Hidden NPC-city growth governor (never shown to players)
    public boolean npcGrowthCapEnabled = true;
    public double npcGrowthNoPlayerBaseline = 64.0;
    public double npcGrowthBenchmarkPercentile = 0.40;
    public double npcGrowthCapitalShare = 0.20;
    public double npcGrowthModestFactorMin = 0.85;
    public double npcGrowthModestFactorMax = 1.00;
    public double npcGrowthCapitalFactorMin = 1.15;
    public double npcGrowthCapitalFactorMax = 1.25;
    public double npcGrowthOrganicRate = 0.35;
    public double npcGrowthProsperityBoost = 0.65;
    public double npcGrowthProsperityCeilingBonusMax = 0.15;
    public double npcGrowthProsperityHalfPoint = 6000.0;
    public double npcGrowthProsperityDecayPerDay = 0.03;
    public boolean offlineCatchUpEnabled = true;
    public int offlineCatchUpMaxDays = 7;

    public NpcGrowthSettings toNpcGrowthSettings() {
        NpcGrowthSettings s = new NpcGrowthSettings();
        s.enabled = npcGrowthCapEnabled;
        s.noPlayerBaseline = npcGrowthNoPlayerBaseline;
        s.benchmarkPercentile = npcGrowthBenchmarkPercentile;
        s.capitalShare = npcGrowthCapitalShare;
        s.modestFactorMin = npcGrowthModestFactorMin;
        s.modestFactorMax = npcGrowthModestFactorMax;
        s.capitalFactorMin = npcGrowthCapitalFactorMin;
        s.capitalFactorMax = npcGrowthCapitalFactorMax;
        s.organicGrowthRate = npcGrowthOrganicRate;
        s.prosperityGrowthBoost = npcGrowthProsperityBoost;
        s.prosperityCeilingBonusMax = npcGrowthProsperityCeilingBonusMax;
        s.prosperityHalfPoint = npcGrowthProsperityHalfPoint;
        s.prosperityDecayPerDay = npcGrowthProsperityDecayPerDay;
        s.offlineCatchUpMaxDays = offlineCatchUpMaxDays;
        s.normalize();
        return s;
    }

    public void normalize() {
        if (eventLogMaxEntries < 10) {
            eventLogMaxEntries = 500;
        } else if (eventLogMaxEntries > 20000) {
            eventLogMaxEntries = 20000;
        }
        if (proximityRadius < 1.0) {
            proximityRadius = 120.0;
        }
        if (npcDespawnRadius < proximityRadius) {
            npcDespawnRadius = Math.max(150.0, proximityRadius);
        }
        if (birdEyeCombatCooldownSeconds < 0) {
            birdEyeCombatCooldownSeconds = 0;
        }
        if (birdEyeActivationCooldownSeconds < 0) {
            birdEyeActivationCooldownSeconds = 0;
        }
        if (birdEyeCeilingClearance < 1) {
            birdEyeCeilingClearance = 1;
        }
        if (maxPopulationPerColony < 0) {
            maxPopulationPerColony = 0;
        }
        if (offlineCatchUpMaxDays < 0) {
            offlineCatchUpMaxDays = 0;
        }
        if (builderMinLightLevel < 0) {
            builderMinLightLevel = 0;
        } else if (builderMinLightLevel > 15) {
            builderMinLightLevel = 15;
        }
        if (nightGatheringRingSpacing < 1.2) {
            nightGatheringRingSpacing = 1.8;
        }
        if (nightGatheringMaxRings < 1) {
            nightGatheringMaxRings = 4;
        }
        if (nativePathStuckSeconds < 3.0) {
            nativePathStuckSeconds = 12.0;
        }
        if (nativePathRetrySeconds < 5.0) {
            nativePathRetrySeconds = 30.0;
        }
        if (nativePathLookaheadBlocks < 3.0 || nativePathLookaheadBlocks > 64.0) {
            nativePathLookaheadBlocks = 24.0;
        }
        if (roadCostMultiplier <= 0.0 || roadCostMultiplier > 1.0) {
            roadCostMultiplier = 0.4;
        }
        if (grassCostMultiplier < 1.0) {
            grassCostMultiplier = 3.0;
        }
        if (cropCostMultiplier < grassCostMultiplier) {
            cropCostMultiplier = Math.max(grassCostMultiplier, 12.0);
        }
        if (roadSearchRadius < 16 || roadSearchRadius > 160) {
            roadSearchRadius = 72;
        }
        if (roadBlockIds == null) {
            roadBlockIds = new java.util.ArrayList<>();
        }
        if (builderSecondsPerBlock <= 0.0 || Double.isNaN(builderSecondsPerBlock)) {
            builderSecondsPerBlock = 60.0;
        }
        if (debugBuildSpeedMultiplier <= 0.0 || Double.isNaN(debugBuildSpeedMultiplier)) {
            debugBuildSpeedMultiplier = 1.0;
        }
    }

    public void applyBuilderPace() {
        com.hycolonies.core.building.BuilderPace.configure(
                builderSecondsPerBlock,
                builderSkillScaling,
                debugBuildSpeedMultiplier,
                builderNightRequiresLight,
                builderMinLightLevel,
                realSecondsPerGameDay
        );
    }

    public static HyColoniesConfig defaults() {
        return new HyColoniesConfig();
    }

    public static HyColoniesConfig loadOrCreate(Path file) throws IOException {
        if (!Files.exists(file)) {
            HyColoniesConfig cfg = defaults();
            cfg.save(file);
            return cfg;
        }
        String raw = Files.readString(file, StandardCharsets.UTF_8);
        HyColoniesConfig parsed = GSON.fromJson(raw, HyColoniesConfig.class);
        HyColoniesConfig cfg = parsed != null ? parsed : defaults();
        cfg.normalize();
        return cfg;
    }

    public void save(Path file) throws IOException {
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(file, GSON.toJson(this), StandardCharsets.UTF_8);
    }
}
