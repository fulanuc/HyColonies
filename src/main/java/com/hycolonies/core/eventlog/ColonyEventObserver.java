package com.hycolonies.core.eventlog;

import com.hycolonies.core.CaravanRecord;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonyStage;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.SiteOriginType;
import com.hycolonies.core.ThreatEventRecord;
import com.hycolonies.core.building.BuildOrder;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.RemovalLogEntry;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.permission.PermissionService;
import com.hycolonies.core.request.ColonyRequest;
import com.hycolonies.core.request.RequestState;
import com.hycolonies.core.request.ResolverType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fills the colony event log by comparing each colony's state with the snapshot taken at the
 * previous observation. This keeps the log independent from the building/roof code paths: any
 * change (command, daily simulation, physical Builder) is picked up on the next observation
 * (after commands, day ticks, periodic polls and before saving).
 *
 * <p>The first observation of a colony only records the baseline, so loading a save never
 * re-logs history. NPC growth milestones never mention the hidden growth cap.
 */
public final class ColonyEventObserver {

    private static final ColonyEventObserver INSTANCE = new ColonyEventObserver();

    public static ColonyEventObserver get() {
        return INSTANCE;
    }

    private static final class BuildingSnap {
        final String typeName;
        final int level;
        final ColonyBuilding.State state;

        BuildingSnap(ColonyBuilding b) {
            this.typeName = b.getType() != null ? b.getType().getDisplayName() : "Prédio";
            this.level = b.getLevel();
            this.state = b.getState();
        }
    }

    private static final class ColonistSnap {
        final String name;
        final boolean employed;
        final String role;
        final long bornDay;
        final boolean nativeResident;

        ColonistSnap(ColonistRecord c) {
            this.name = c.getName();
            this.employed = c.getWorkBuildingId() != null && !c.getWorkBuildingId().isBlank();
            this.role = c.getRole() != null ? ColonistRecord.roleDisplayName(c.getRole()) : "";
            this.bornDay = c.getBornDay();
            this.nativeResident = c.isNativeResident();
        }
    }

    private static final class SiteSnap {
        Map<String, BuildingSnap> buildings = new HashMap<>();
        Map<String, Boolean> orderCompleted = new HashMap<>();
        Map<String, BuildOrder.OrderType> orderTypes = new HashMap<>();
        Map<String, String> orderBuildings = new HashMap<>();
        Map<String, ColonistSnap> colonists = new HashMap<>();
        Map<String, RequestState> requests = new HashMap<>();
        Map<String, Boolean> requestForPlayer = new HashMap<>();
        Map<String, String> requestLabels = new HashMap<>();
        int removalLogSize;
        String lastRemovalKey;
        boolean nightGathering;
        ColonyStage stage;
        int population;
    }

    private final Map<String, SiteSnap> snapshots = new ConcurrentHashMap<>();
    private final Map<String, CaravanRecord.Status> caravanStatus = new ConcurrentHashMap<>();
    private final Set<String> seenThreats = ConcurrentHashMap.newKeySet();
    private volatile boolean worldBaselined = false;
    private volatile PermissionService.Actor currentActor;

    public void setCurrentActor(PermissionService.Actor actor) {
        this.currentActor = actor;
    }

    public void clearCurrentActor() {
        this.currentActor = null;
    }

    public synchronized void reset() {
        snapshots.clear();
        caravanStatus.clear();
        seenThreats.clear();
        worldBaselined = false;
    }

    /** Observes every colony and the world-level caravan/threat lists. */
    public synchronized void observe(ColonyWorldRegistry registry) {
        if (registry == null) {
            return;
        }
        long day = registry.getCurrentDay();
        boolean baselineWorld = !worldBaselined;
        for (ColonySite site : registry.getSites()) {
            observeSite(site, day);
        }
        observeCaravans(registry, day, baselineWorld);
        observeThreats(registry, day, baselineWorld);
        worldBaselined = true;
    }

    private void observeSite(ColonySite site, long day) {
        if (site == null || site.getId() == null) {
            return;
        }
        SiteSnap now = snap(site);
        SiteSnap before = snapshots.put(site.getId(), now);
        if (before == null) {
            return;
        }
        ColonyEventLog log = site.getEventLog();
        PermissionService.Actor actor = currentActor;
        String actorUuid = actor != null && !actor.console() && actor.uuid() != null ? actor.uuid().toString() : null;
        String actorName = actor != null ? actor.displayName() : null;

        // Buildings
        for (Map.Entry<String, BuildingSnap> e : now.buildings.entrySet()) {
            BuildingSnap b = e.getValue();
            BuildingSnap old = before.buildings.get(e.getKey());
            String label = b.typeName + " (" + e.getKey() + ")";
            if (old == null) {
                if (b.level > 0 && b.state == ColonyBuilding.State.ACTIVE) {
                    log.add(day, ColonyEventCategory.BUILDING, label + " foi registrada já construida (nível " + b.level + ").", actorUuid, actorName);
                } else {
                    log.add(day, ColonyEventCategory.BUILDING, label + " foi posicionada e entrou na fila do Construtor.", actorUuid, actorName);
                }
                continue;
            }
            if (b.level > old.level) {
                if (old.level <= 0) {
                    log.add(day, ColonyEventCategory.BUILDING, label + " foi concluida (nível " + b.level + ").", null, null);
                } else {
                    log.add(day, ColonyEventCategory.BUILDING, label + " foi melhorada do nível " + old.level + " para o nível " + b.level + ".", null, null);
                }
            }
            if (b.state != old.state && b.state == ColonyBuilding.State.DECONSTRUCTING) {
                log.add(day, ColonyEventCategory.BUILDING, "Demolicao de " + label + " comecou.", actorUuid, actorName);
            }
        }
        for (Map.Entry<String, BuildingSnap> e : before.buildings.entrySet()) {
            if (!now.buildings.containsKey(e.getKey())) {
                log.add(day, ColonyEventCategory.BUILDING,
                        e.getValue().typeName + " (" + e.getKey() + ") foi demolida; os blocos voltaram para o Armazém.", actorUuid, actorName);
            }
        }

        // Orders: start of construction and completed repairs
        for (BuildOrder o : site.getBuildOrderQueue().getOrders()) {
            if (o == null || o.getId() == null) {
                continue;
            }
            Boolean wasDone = before.orderCompleted.get(o.getId());
            BuildOrder.OrderType type = o.getOrderType();
            String bLabel = buildingLabel(site, before, o.getBuildingId());
            if (wasDone == null) {
                if (type == BuildOrder.OrderType.REPAIR) {
                    log.add(day, ColonyEventCategory.BUILDING, "Reparo de " + bLabel + " foi solicitado.", actorUuid, actorName);
                } else if (type == BuildOrder.OrderType.UPGRADE) {
                    log.add(day, ColonyEventCategory.BUILDING, "Melhoria de " + bLabel + " para o nível " + o.getToLevel() + " foi solicitada.", actorUuid, actorName);
                }
                continue;
            }
            if (!wasDone && o.isCompleted()) {
                if (type == BuildOrder.OrderType.REPAIR) {
                    log.add(day, ColonyEventCategory.BUILDING, "Reparo de " + bLabel + " foi concluido.", null, null);
                } else if (type == BuildOrder.OrderType.BUILD && before.buildings.containsKey(o.getBuildingId())) {
                    // completion is also covered by the level change; avoid duplicates
                }
            }
        }

        // Colonists
        for (Map.Entry<String, ColonistSnap> e : now.colonists.entrySet()) {
            ColonistSnap c = e.getValue();
            ColonistSnap old = before.colonists.get(e.getKey());
            if (old == null) {
                if (c.bornDay >= day && day > 0 && !c.nativeResident) {
                    log.add(day, ColonyEventCategory.COLONIST, c.name + " nasceu na colônia.", null, null);
                } else {
                    log.add(day, ColonyEventCategory.COLONIST, c.name + (c.nativeResident ? " (morador nativo)" : "") + " chegou a colônia.", null, null);
                }
                continue;
            }
            if (!old.employed && c.employed) {
                log.add(day, ColonyEventCategory.COLONIST, c.name + " foi contratado(a) como " + c.role + ".", actorUuid, actorName);
            } else if (old.employed && !c.employed) {
                log.add(day, ColonyEventCategory.COLONIST, c.name + " foi demitido(a) de " + old.role + ".", actorUuid, actorName);
            }
        }
        for (Map.Entry<String, ColonistSnap> e : before.colonists.entrySet()) {
            if (!now.colonists.containsKey(e.getKey())) {
                log.add(day, ColonyEventCategory.COLONIST, e.getValue().name + " não faz mais parte da colônia (morreu ou partiu).", null, null);
            }
        }

        // Requests
        for (ColonyRequest r : site.getRequests()) {
            if (r == null || r.getId() == null) {
                continue;
            }
            boolean forPlayer = r.getResolverType() == ResolverType.PLAYER;
            Boolean wasForPlayer = before.requestForPlayer.get(r.getId());
            RequestState oldState = before.requests.get(r.getId());
            String label = requestLabel(r);
            if (oldState == null) {
                if (forPlayer && r.isOpen()) {
                    log.add(day, ColonyEventCategory.REQUEST, "Pedido aberto para o jogador: " + label + ".", null, null);
                }
            } else {
                if (forPlayer && !Boolean.TRUE.equals(wasForPlayer) && r.isOpen()) {
                    log.add(day, ColonyEventCategory.REQUEST, "Pedido aberto para o jogador: " + label + ".", null, null);
                }
                if (oldState.isOpen() && r.getState() == RequestState.DELIVERED) {
                    boolean byPlayer = r.getResolverType() == ResolverType.PLAYER;
                    log.add(day, ColonyEventCategory.REQUEST, "Pedido atendido" + (byPlayer ? " pelo jogador" : "") + ": " + label + ".",
                            byPlayer ? actorUuid : null, byPlayer ? actorName : null);
                }
            }
        }

        // Warehouse removals (blocks cleared by the Builder and stored)
        List<RemovalLogEntry> removals = site.getRemovalLog();
        List<RemovalLogEntry> fresh = new ArrayList<>();
        if (!removals.isEmpty()) {
            int idx = -1;
            if (before.lastRemovalKey != null) {
                for (int i = removals.size() - 1; i >= 0; i--) {
                    if (before.lastRemovalKey.equals(removalKey(removals.get(i)))) {
                        idx = i;
                        break;
                    }
                }
            }
            if (idx >= 0) {
                fresh.addAll(removals.subList(idx + 1, removals.size()));
            } else if (before.lastRemovalKey == null) {
                fresh.addAll(removals);
            } else {
                int grew = Math.max(0, removals.size() - before.removalLogSize);
                fresh.addAll(removals.subList(removals.size() - Math.min(grew, removals.size()), removals.size()));
            }
        }
        if (!fresh.isEmpty()) {
            Map<String, Integer> byBlock = new LinkedHashMap<>();
            for (RemovalLogEntry r : fresh) {
                byBlock.merge(r.getBlockId() != null ? r.getBlockId() : "?", 1, Integer::sum);
            }
            List<String> parts = new ArrayList<>();
            for (Map.Entry<String, Integer> e : byBlock.entrySet()) {
                parts.add(e.getValue() + "x " + e.getKey());
            }
            log.add(day, ColonyEventCategory.WAREHOUSE, "O Construtor removeu " + fresh.size()
                    + " bloco(s)/objeto(s) de areas de obra e guardou no Armazem: " + String.join(", ", parts) + ".", null, null);
        }

        // Night gathering
        if (!before.nightGathering && now.nightGathering) {
            log.add(day, ColonyEventCategory.GATHERING, "Os colonos se reuniram ao redor da fogueira para a noite.", null, null);
        } else if (before.nightGathering && !now.nightGathering) {
            log.add(day, ColonyEventCategory.GATHERING, "A reuniao noturna na fogueira terminou.", null, null);
        }

        // Growth milestones (never reveal the hidden NPC cap)
        if (before.stage != now.stage && now.stage != null) {
            log.add(day, ColonyEventCategory.GROWTH, "A colônia avancou para o estagio " + stageLabel(now.stage) + ".", null, null);
        }
        if (site.getOriginType() != SiteOriginType.PLAYER_COLONY) {
            int[] marks = {10, 20, 30, 50, 75, 100, 150, 200};
            for (int m : marks) {
                if (before.population < m && now.population >= m) {
                    log.add(day, ColonyEventCategory.GROWTH, "A população chegou a " + m + " habitantes.", null, null);
                }
            }
        } else {
            int[] marks = {5, 10, 20, 30, 50, 75, 100};
            for (int m : marks) {
                if (before.population < m && now.population >= m) {
                    log.add(day, ColonyEventCategory.GROWTH, "A população chegou a " + m + " habitantes.", null, null);
                }
            }
        }
    }

    private void observeCaravans(ColonyWorldRegistry registry, long day, boolean baseline) {
        for (CaravanRecord c : registry.getCaravans()) {
            if (c == null || c.getId() == null) {
                continue;
            }
            CaravanRecord.Status old = caravanStatus.put(c.getId(), c.getStatus());
            if (baseline) {
                continue;
            }
            String from = colonyName(registry, c.getOriginColonyId());
            String to = colonyName(registry, c.getDestinationColonyId());
            String cargo = String.format(Locale.US, "%.0f de %s", c.getQuantity(),
                    c.getCommodity() != null ? c.getCommodity().name().toLowerCase(Locale.ROOT) : "mercadoria");
            if (old == null) {
                String msg = "Caravana " + c.getId() + " partiu de " + from + " para " + to + " com " + cargo + ".";
                logTo(registry, c.getOriginColonyId(), day, ColonyEventCategory.TRADE, msg);
                logTo(registry, c.getDestinationColonyId(), day, ColonyEventCategory.TRADE, msg);
            } else if (old != c.getStatus() && c.getStatus() != null) {
                if (c.getStatus() == CaravanRecord.Status.DELIVERED) {
                    String msg = "Caravana " + c.getId() + " de " + from + " chegou a " + to + " com " + cargo + ".";
                    logTo(registry, c.getOriginColonyId(), day, ColonyEventCategory.TRADE, msg);
                    logTo(registry, c.getDestinationColonyId(), day, ColonyEventCategory.TRADE, msg);
                } else if (c.getStatus() == CaravanRecord.Status.AMBUSHED) {
                    String msg = "Caravana " + c.getId() + " de " + from + " para " + to + " foi emboscada.";
                    logTo(registry, c.getOriginColonyId(), day, ColonyEventCategory.TRADE, msg);
                    logTo(registry, c.getDestinationColonyId(), day, ColonyEventCategory.TRADE, msg);
                }
            }
        }
    }

    private void observeThreats(ColonyWorldRegistry registry, long day, boolean baseline) {
        for (ThreatEventRecord t : registry.getRecentThreats()) {
            if (t == null) {
                continue;
            }
            String key = t.getDay() + "|" + t.getTargetColonyId() + "|" + t.getThreatType() + "|" + t.getSummary();
            if (!seenThreats.add(key) || baseline) {
                continue;
            }
            String kind = t.getThreatType() != null ? threatLabel(t.getThreatType().name()) : "ameaca";
            String msg = (t.isRepelled() ? "Ataque repelido: " : "Ataque sofrido: ") + kind
                    + (t.getPopulationLoss() > 0 ? " (" + t.getPopulationLoss() + " baixa(s))" : "") + ".";
            logTo(registry, t.getTargetColonyId(), day, ColonyEventCategory.RAID, msg);
        }
    }

    private static void logTo(ColonyWorldRegistry registry, String colonyId, long day, ColonyEventCategory cat, String msg) {
        if (colonyId == null) {
            return;
        }
        registry.findSite(colonyId).ifPresent(s -> s.getEventLog().add(day, cat, msg, null, null));
    }

    private static String colonyName(ColonyWorldRegistry registry, String id) {
        return registry.findSite(id).map(ColonySite::getName).orElse(id != null ? id : "?");
    }

    private static String threatLabel(String type) {
        return switch (type) {
            case "BANDIT_RAID" -> "ataque de bandidos";
            case "RIVAL_SKIRMISH" -> "escaramuça com rivais";
            case "BEAST_INCURSION" -> "incursao de feras";
            case "SIEGE_WARBAND" -> "bando de cerco";
            default -> type.toLowerCase(Locale.ROOT);
        };
    }

    private static String stageLabel(ColonyStage stage) {
        return switch (stage) {
            case DORMANT_RUIN -> "ruina adormecida";
            case SELECTED_FOR_REVIVAL -> "escolhida para renascer";
            case PIONEERS_ARRIVED -> "pioneiros chegaram";
            case REBUILDING_HALL -> "reconstruindo a Prefeitura";
            case BUILDING_WORKSHOPS -> "construindo oficinas";
            case ESTABLISHING_WAREHOUSE -> "estabelecendo o Armazém";
            case THRIVING_COLONY -> "colônia prospera";
            case FAILED_RUIN -> "ruina abandonada";
        };
    }

    private static String buildingLabel(ColonySite site, SiteSnap before, String buildingId) {
        if (buildingId == null) {
            return "prédio";
        }
        return site.findBuilding(buildingId)
                .map(b -> b.getType().getDisplayName() + " (" + buildingId + ")")
                .orElseGet(() -> {
                    BuildingSnap s = before.buildings.get(buildingId);
                    return (s != null ? s.typeName : "Prédio") + " (" + buildingId + ")";
                });
    }

    private static String requestLabel(ColonyRequest r) {
        String label = r.getDisplayLabel();
        if (label == null || label.isBlank()) {
            label = r.getQuantityRequested() + "x " + r.getItemId();
        }
        return r.getId() + " - " + label;
    }

    private static String removalKey(RemovalLogEntry r) {
        return r.getGameDay() + "|" + r.getBuildingId() + "|" + r.getX() + "|" + r.getY() + "|" + r.getZ() + "|" + r.getBlockId();
    }

    private static SiteSnap snap(ColonySite site) {
        SiteSnap s = new SiteSnap();
        for (ColonyBuilding b : site.getBuildings()) {
            if (b != null && b.getId() != null) {
                s.buildings.put(b.getId(), new BuildingSnap(b));
            }
        }
        for (BuildOrder o : site.getBuildOrderQueue().getOrders()) {
            if (o != null && o.getId() != null) {
                s.orderCompleted.put(o.getId(), o.isCompleted());
                s.orderTypes.put(o.getId(), o.getOrderType());
                s.orderBuildings.put(o.getId(), o.getBuildingId());
            }
        }
        site.ensureColonistsInitialized();
        for (ColonistRecord c : site.getColonists()) {
            if (c != null && c.getId() != null) {
                s.colonists.put(c.getId(), new ColonistSnap(c));
            }
        }
        for (ColonyRequest r : site.getRequests()) {
            if (r != null && r.getId() != null) {
                s.requests.put(r.getId(), r.getState());
                s.requestForPlayer.put(r.getId(), r.getResolverType() == ResolverType.PLAYER);
                s.requestLabels.put(r.getId(), requestLabel(r));
            }
        }
        List<RemovalLogEntry> removals = site.getRemovalLog();
        s.removalLogSize = removals.size();
        s.lastRemovalKey = removals.isEmpty() ? null : removalKey(removals.get(removals.size() - 1));
        s.nightGathering = site.isNightGatheringActive();
        s.stage = site.getStage();
        s.population = site.getEconomy() != null ? site.getEconomy().getTotalPopulation() : 0;
        return s;
    }
}
