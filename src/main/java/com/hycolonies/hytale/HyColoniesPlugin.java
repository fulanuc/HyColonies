package com.hycolonies.hytale;

import com.hycolonies.core.CaravanSystem;
import com.hycolonies.core.ColonyPersistenceCodec;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.SiteOriginType;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.RevitalizationEngine;
import com.hycolonies.core.ThreatDirector;
import com.hycolonies.core.WorldTimeCoordinator;
import com.hycolonies.core.growth.OfflineCatchUp;
import com.hycolonies.hytale.preview.BuildingPreviewRenderer;
import com.hycolonies.hytale.preview.CityCanePlanningTracker;
import com.hycolonies.hytale.preview.DisplayDebugBuildingPreviewRenderer;
import com.hycolonies.hytale.preview.ReservedAreaPlaceBlockSystem;
import com.hypixel.hytale.server.core.event.events.player.PlayerDisconnectEvent;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * HyColonies standalone server plugin entrypoint for Hytale 0.8.x.
 */
public class HyColoniesPlugin extends JavaPlugin {

    private static final String CONFIG_FILE = "config.json";
    private static final String REGISTRY_FILE = "world-colonies.json";

    private HyColoniesConfig config;
    private ColonyWorldRegistry registry;
    private WorldTimeCoordinator coordinator;
    private SettlementBuilder settlementBuilder;
    private ColonyEntityManager entityManager;
    private NpcRemovalQueue npcRemovalQueue;
    private WorldProximityCoordinator proximityCoordinator;
    private HyColoniesCommandHandler commandHandler;
    private BirdEyePlacementController birdEyePlacement;
    private BuildingPreviewRenderer buildingPreviewRenderer;
    private CityCanePlanningTracker planningTracker;
    private ScheduledFuture<?> dayTickerTask;
    private ScheduledFuture<?> proximityPollTask;

    public HyColoniesPlugin(JavaPluginInit init) {
        super(init);
    }

    @Override
    protected void setup() {
        Path dataDir = getDataDirectory();
        markDataDirectoryAsPack(dataDir);
        try {
            this.config = HyColoniesConfig.loadOrCreate(dataDir.resolve(CONFIG_FILE));
            this.registry = ColonyPersistenceCodec.loadFromFile(dataDir.resolve(REGISTRY_FILE), config.worldSeed);
        } catch (IOException e) {
            getLogger().atSevere().withCause(e).log("[HyColonies] Failed to load data files; falling back to defaults.");
            this.config = HyColoniesConfig.defaults();
            this.registry = new ColonyWorldRegistry(config.worldSeed);
        }

        if (config.autoBootstrapSampleSites && registry.getSites().isEmpty()) {
            bootstrapStarterRegion();
        }
        config.applyBuilderPace();
        com.hycolonies.core.housing.PopulationCap.configure(config.maxPopulationPerColony);
        com.hycolonies.core.permission.PermissionService.setEnabled(config.permissionsEnabled);
        com.hycolonies.core.eventlog.ColonyEventLog.setMaxEntries(config.eventLogMaxEntries);
        com.hycolonies.core.eventlog.ColonyEventObserver.get().reset();
        com.hycolonies.core.eventlog.ColonyEventObserver.get().observe(registry);
        for (ColonySite site : registry.getSites()) {
            if (site.getOriginType() == SiteOriginType.PLAYER_COLONY) {
                site.setRequestDrivenBuilding(config.builderUsesRequestSystem);
            }
        }
        int seeded = com.hycolonies.core.building.NativeVillageDevelopment.seedAll(registry);
        if (seeded > 0) {
            getLogger().atInfo().log("[HyColonies] Seeded Town Hall construction for %d NPC settlement(s).", seeded);
        }

        this.coordinator = new WorldTimeCoordinator(
                registry,
                new RevitalizationEngine(config.stageDurationDays, config.revivalFailureChance, config.failureCooldownDays),
                new CaravanSystem(config.maxCaravansPerDay, config.caravanBaseTravelDays),
                new ThreatDirector(config.threatBaseChance)
        );
        this.coordinator.getGrowthGovernor().setSettings(config.toNpcGrowthSettings());
        this.settlementBuilder = new SettlementBuilder();
        this.settlementBuilder.setColonyRegistry(registry);
        this.npcRemovalQueue = new NpcRemovalQueue();
        this.entityManager = new ColonyEntityManager(npcRemovalQueue);
        getEntityStoreRegistry().registerSystem(new NpcRemovalTickSystem(npcRemovalQueue));
        this.proximityCoordinator = new WorldProximityCoordinator(
                coordinator,
                config,
                settlementBuilder,
                entityManager,
                this::saveRegistryQuietly
        );
        this.commandHandler = new HyColoniesCommandHandler(coordinator, this::saveRegistryQuietly);

        this.buildingPreviewRenderer = new DisplayDebugBuildingPreviewRenderer();
        this.planningTracker = new CityCanePlanningTracker(buildingPreviewRenderer);
        this.birdEyePlacement = new BirdEyePlacementController(this);
        this.proximityCoordinator.setPlanningContext(planningTracker, birdEyePlacement);
        getEntityStoreRegistry().registerSystem(new ReservedAreaPlaceBlockSystem(registry, buildingPreviewRenderer));
        getEntityStoreRegistry().registerSystem(new com.hycolonies.hytale.permission.ColonyPermissionBlockSystem(registry));
        {
            var blockPerms = new com.hycolonies.hytale.permission.ColonyPermissionBlockSystem(registry);
            getEntityStoreRegistry().registerSystem(blockPerms.breakListener());
            getEntityStoreRegistry().registerSystem(blockPerms.damageListener());
        }
        getEntityStoreRegistry().registerSystem(new com.hycolonies.hytale.permission.ColonyPermissionUseBlockSystem(registry));
        getEntityStoreRegistry().registerSystem(new com.hycolonies.hytale.housing.HouseNameplateService(registry));
        getEntityStoreRegistry().registerSystem(new com.hycolonies.hytale.permission.ColonyPermissionDamageSystem(registry));
        getEntityStoreRegistry().registerSystem(new BirdEyeCombatDamageSystem(birdEyePlacement));
        getEventRegistry().register(PlayerDisconnectEvent.class, birdEyePlacement::onDisconnect);
        getEventRegistry().registerGlobal(com.hypixel.hytale.server.core.universe.world.events.ChunkSectionPreLoadProcessEvent.class,
                com.hycolonies.hytale.flag.LegacyBannerMigration::onSectionPreLoad);

        com.hycolonies.hytale.map.ColonyIdentityBootstrap.install(this, registry);
        getCommandRegistry().registerCommand(new HyColoniesCommand(this, commandHandler));
        getLogger().atInfo().log("[HyColonies] Setup complete (Day %d, %d registered sites).",
                registry.getCurrentDay(), registry.getSites().size());
    }

    @Override
    protected void start() {
        synchronized (this) {
            long caughtUp = OfflineCatchUp.apply(coordinator, System.currentTimeMillis(),
                    config.realSecondsPerGameDay, config.offlineCatchUpMaxDays, config.offlineCatchUpEnabled);
            if (caughtUp > 0L) {
                getLogger().atInfo().log("[HyColonies] Offline catch-up simulated %d day(s); now Day %d.",
                        caughtUp, registry.getCurrentDay());
                saveRegistryQuietly();
            }
        }
        long dayPeriodSeconds = Math.max(10L, config.realSecondsPerGameDay);
        this.dayTickerTask = getTaskRegistry().scheduleAtFixedRate(() -> {
            synchronized (this) {
                coordinator.tickOneDay();
                com.hycolonies.core.eventlog.ColonyEventObserver.get().observe(registry);
                Universe u = Universe.get();
                if (u != null) {
                    for (World world : u.getWorlds().values()) {
                        ColonistNameplateSync.syncAllWorldNameplates(world, registry);
                    }
                }
                if (config.autoSaveIntervalDays > 0
                        && registry.getCurrentDay() % config.autoSaveIntervalDays == 0) {
                    saveRegistryQuietly();
                }
            }
        }, dayPeriodSeconds, dayPeriodSeconds, TimeUnit.SECONDS);

        long pollSeconds = Math.max(2L, config.proximityPollIntervalSeconds);
        this.proximityPollTask = getTaskRegistry().scheduleAtFixedRate(() -> {
            try {
                Universe universe = Universe.get();
                if (universe == null) {
                    return;
                }
                for (World world : universe.getWorlds().values()) {
                    proximityCoordinator.pollWorld(world);
                    com.hycolonies.hytale.map.ColonyIdentityBootstrap.onWorldPoll(world);
                }
                synchronized (HyColoniesPlugin.this) {
                    com.hycolonies.core.eventlog.ColonyEventObserver.get().observe(registry);
                }
            } catch (RuntimeException e) {
                getLogger().atWarning().withCause(e).log("[HyColonies] Proximity poll error");
            }
        }, pollSeconds, pollSeconds, TimeUnit.SECONDS);

        getLogger().atInfo().log(
                "[HyColonies] Living-world coordinator started (day=%ds, proximityPoll=%ds, physicalBuild=%s, liveNpcs=%s).",
                dayPeriodSeconds, pollSeconds, config.enablePhysicalBuilding, config.enableLiveNpcs
        );
    }

    @Override
    protected void shutdown() {
        if (birdEyePlacement != null) {
            birdEyePlacement.shutdown();
        }
        if (dayTickerTask != null) {
            dayTickerTask.cancel(false);
        }
        if (proximityPollTask != null) {
            proximityPollTask.cancel(false);
        }
        try {
            Universe universe = Universe.get();
            if (universe != null && entityManager != null) {
                for (World world : universe.getWorlds().values()) {
                    entityManager.despawnTransientOnShutdown(world);
                }
            }
        } catch (RuntimeException ignored) {
            // Best-effort cleanup on shutdown
        }
        saveRegistryQuietly();
        getLogger().atInfo().log("[HyColonies] Saved %d sites on Day %d. Shutdown complete.",
                registry.getSites().size(), registry.getCurrentDay());
    }

    public synchronized WorldTimeCoordinator getCoordinator() {
        return coordinator;
    }

    public BuildingPreviewRenderer getBuildingPreviewRenderer() {
        return buildingPreviewRenderer;
    }

    public CityCanePlanningTracker getPlanningTracker() {
        return planningTracker;
    }

    public BirdEyePlacementController getBirdEyePlacement() {
        return birdEyePlacement;
    }

    public HyColoniesConfig getConfig() {
        return config;
    }

    public SettlementBuilder getSettlementBuilder() {
        return settlementBuilder;
    }

    public ColonyEntityManager getEntityManager() {
        return entityManager;
    }

    /**
     * Founds a player colony through blueprints: Town Hall and Builder's Hut become level-0
     * construction sites and a colonist becomes the Builder (no procedural blocks are placed).
     * Live NPCs are spawned right away when enabled, as the old {@code materializeColonyNow} did.
     */
    public String foundColonyByBlueprints(World world, ColonySite site) {
        if (site == null) {
            return "";
        }
        if (site.getOriginType() == com.hycolonies.core.SiteOriginType.PLAYER_COLONY) {
            site.setRequestDrivenBuilding(config.builderUsesRequestSystem);
        }
        long day = registry != null ? registry.getCurrentDay() : 0L;
        com.hycolonies.core.building.NativeVillageDevelopment.seedPlayerColonyFoundation(site, day);
        if (config.enableLiveNpcs && world != null) {
            entityManager.applyProximityAction(world, site, NpcProximityHysteresis.Action.SPAWN, config.maxVisibleNpcsPerColony);
        }
        saveRegistryQuietly();
        return "Prefeitura e Cabana do Construtor marcadas como obra: o Construtor vai ergue-las pelas plantas.";
    }

    public synchronized HyColoniesOverviewSnapshot buildOverviewSnapshot() {
        return HyColoniesOverviewSnapshot.fromRegistry(registry);
    }

    public synchronized String applyDebugSpeed(String raw) {
        com.hycolonies.core.building.BuilderPace pace = null;
        if (raw != null && !raw.isBlank()) {
            String cleaned = raw.startsWith("--multiplier=") ? raw.substring("--multiplier=".length()) : raw;
            cleaned = cleaned.toLowerCase(java.util.Locale.ROOT).replace("x", "").replace(",", ".");
            double m;
            try {
                m = Double.parseDouble(cleaned);
            } catch (NumberFormatException e) {
                return "[HyColonies] Multiplicador inválido: " + raw;
            }
            if (m <= 0.0) {
                return "[HyColonies] O multiplicador precisa ser maior que zero.";
            }
            com.hycolonies.core.building.BuilderPace.setDebugMultiplier(m);
            config.debugBuildSpeedMultiplier = com.hycolonies.core.building.BuilderPace.getDebugMultiplier();
            try {
                config.save(getDataDirectory().resolve(CONFIG_FILE));
            } catch (java.io.IOException ignored) {
                // keep runtime value even if config cannot be saved
            }
        }
        return "[HyColonies] Velocidade de construção debug x"
                + String.format(java.util.Locale.US, "%.2f", com.hycolonies.core.building.BuilderPace.getDebugMultiplier())
                + " | " + com.hycolonies.core.building.BuilderPace.describe(null);
    }

    public synchronized void saveRegistryQuietly() {
        if (registry == null) {
            return;
        }
        try {
            com.hycolonies.core.eventlog.ColonyEventObserver.get().observe(registry);
        } catch (RuntimeException ignored) {
            // Logging must never block saving.
        }
        try {
            ColonyPersistenceCodec.saveToFile(registry, getDataDirectory().resolve(REGISTRY_FILE));
        } catch (IOException e) {
            getLogger().atWarning().withCause(e).log("[HyColonies] Failed to save world-colonies.json");
        }
    }

    private void bootstrapStarterRegion() {
        registry.registerNativeVillage("oakvale", "Oakvale", 120, 64, -80, ColonySpecialization.FARMING);
        registry.registerNativeVillage("ironcrag", "Ironcrag", -340, 72, 260, ColonySpecialization.MINING);
        registry.registerNativeVillage("emberforge", "Emberforge", 410, 68, 390, ColonySpecialization.SMITHING);
        registry.registerAbandonedRuin("old-watch", "Old Watch Ruin", -150, 65, -420, config.ruinRevitalizationChance);
        saveRegistryQuietly();
    }

    /**
     * The plugin data folder is {@code mods/HyColonies_HyColonies} (relative to the server working
     * directory). The asset module also scans that {@code mods} folder for packs and warned
     * "Skipping pack at HyColonies_HyColonies: missing or invalid manifest.json" on every start after
     * the first. A manifest with its own pack name and IncludesAssetPack=false makes the folder a
     * valid, asset-less pack entry instead, without colliding with the mod's own pack.
     */
    private void markDataDirectoryAsPack(Path dataDir) {
        try {
            if (dataDir == null) {
                return;
            }
            java.nio.file.Files.createDirectories(dataDir);
            Path manifest = dataDir.resolve("manifest.json");
            if (java.nio.file.Files.exists(manifest)) {
                return;
            }
            String json = "{\n"
                    + "  \"Group\": \"HyColonies\",\n"
                    + "  \"Name\": \"HyColoniesData\",\n"
                    + "  \"Version\": \"0.1.0\",\n"
                    + "  \"Description\": \"HyColonies plugin data folder (config and saved colonies), not an asset pack.\",\n"
                    + "  \"IncludesAssetPack\": false\n"
                    + "}\n";
            java.nio.file.Files.writeString(manifest, json);
        } catch (Exception e) {
            getLogger().atWarning().log("[HyColonies] Could not write data folder manifest: " + e.getMessage());
        }
    }
}
