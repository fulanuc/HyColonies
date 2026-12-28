package com.hycolonies.hytale;

import com.hycolonies.core.CaravanSystem;
import com.hycolonies.core.ColonyPersistenceCodec;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.RevitalizationEngine;
import com.hycolonies.core.ThreatDirector;
import com.hycolonies.core.WorldTimeCoordinator;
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
    private ScheduledFuture<?> dayTickerTask;
    private ScheduledFuture<?> proximityPollTask;

    public HyColoniesPlugin(JavaPluginInit init) {
        super(init);
    }

    @Override
    protected void setup() {
        Path dataDir = getDataDirectory();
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

        this.coordinator = new WorldTimeCoordinator(
                registry,
                new RevitalizationEngine(config.stageDurationDays, config.revivalFailureChance, config.failureCooldownDays),
                new CaravanSystem(config.maxCaravansPerDay, config.caravanBaseTravelDays),
                new ThreatDirector(config.threatBaseChance)
        );
        this.settlementBuilder = new SettlementBuilder();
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

        this.birdEyePlacement = new BirdEyePlacementController(this);
        getEntityStoreRegistry().registerSystem(new BirdEyeCombatDamageSystem(birdEyePlacement));
        getEventRegistry().register(PlayerDisconnectEvent.class, birdEyePlacement::onDisconnect);

        getCommandRegistry().registerCommand(new HyColoniesCommand(this, commandHandler));
        getLogger().atInfo().log("[HyColonies] Setup complete (Day %d, %d registered sites).",
                registry.getCurrentDay(), registry.getSites().size());
    }

    @Override
    protected void start() {
        long dayPeriodSeconds = Math.max(10L, config.realSecondsPerGameDay);
        this.dayTickerTask = getTaskRegistry().scheduleAtFixedRate(() -> {
            synchronized (this) {
                coordinator.tickOneDay();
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

    public int materializeColonyNow(World world, ColonySite site, boolean forceRebuild) {
        int planned = settlementBuilder.materializeIncremental(world, site, forceRebuild);
        if (config.enableLiveNpcs && world != null) {
            entityManager.applyProximityAction(world, site, NpcProximityHysteresis.Action.SPAWN, config.maxVisibleNpcsPerColony);
        }
        return planned;
    }

    public synchronized HyColoniesOverviewSnapshot buildOverviewSnapshot() {
        return HyColoniesOverviewSnapshot.fromRegistry(registry);
    }

    public synchronized void saveRegistryQuietly() {
        if (registry == null) {
            return;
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
}
