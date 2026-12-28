package com.hycolonies.hytale;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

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

    // Physical & visual layer settings
    public double proximityRadius = 120.0;
    public double npcDespawnRadius = 150.0;
    public int maxVisibleNpcsPerColony = 10;
    public double discoveryMinSpacing = 240.0;
    public long proximityPollIntervalSeconds = 5L;
    public boolean enablePhysicalBuilding = true;
    public boolean enableLiveNpcs = true;
    public boolean enableAutoDiscovery = true;

    // Bird's-eye placement & anti-exploit settings
    public boolean allowBirdEyePlacement = true;
    public boolean requireCityCane = true;
    public int birdEyeCombatCooldownSeconds = 15;
    public int birdEyeActivationCooldownSeconds = 15;
    public int birdEyeCeilingClearance = 2;

    public void normalize() {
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
