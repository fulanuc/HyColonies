package com.hycolonies.hytale;

import com.hycolonies.core.CaravanRecord;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonyStage;
import com.hycolonies.core.ThreatEventRecord;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.npc.INonPlayerCharacter;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.npc.NPCPlugin;
import it.unimi.dsi.fastutil.Pair;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Manages live Hytale 0.8.3 NPCs for active colonies, arriving caravans, and dynamic raids.
 * Settler NPCs are tracked by persisted UUID on {@link ColonySite} and bound to persistent
 * {@link ColonistRecord} entries with synchronized overhead {@link com.hypixel.hytale.server.core.entity.nameplate.Nameplate}.
 * Proximity despawns are queued and flushed on the EntityStore tick instead of removing entities from arbitrary callbacks.
 */
public class ColonyEntityManager {

    private static final String[] SETTLER_ROLE_CANDIDATES = {
            "HyColonies_Colonist", "Test_Tag_PlayerTestModel_V"
    };
    private static final String[] MERCHANT_ROLE_CANDIDATES = {
            "Kweebec_Merchant", "Feran_Merchant", "Kweebec_Elder", "Villager"
    };
    private static final String[] RAIDER_ROLE_CANDIDATES = {
            "Trork_Warrior", "Trork_Hunter", "Skeleton_Fighter", "Outlander_Hunter", "Bandit"
    };

    private record SpawnedNpc(Ref<EntityStore> ref, String uuid) {
    }

    private final NpcRemovalQueue removalQueue;
    private final List<String> transientEventNpcUuids = new ArrayList<>();

    public ColonyEntityManager(NpcRemovalQueue removalQueue) {
        this.removalQueue = removalQueue;
    }

    /**
     * Applies a hysteresis action for one colony. Returns true if the persisted UUID list or colonist links changed.
     */
    public boolean applyProximityAction(
            World world,
            ColonySite site,
            NpcProximityHysteresis.Action action,
            int maxVisibleNpcs
    ) {
        if (world == null || site == null || action == null) {
            return false;
        }
        boolean visitorChanged = false;
        try {
            visitorChanged = syncVisitors(world, site, action);
        } catch (RuntimeException e) {
            java.util.logging.Logger.getLogger(ColonyEntityManager.class.getName())
                    .log(java.util.logging.Level.WARNING, "[HyColonies] Falha ao atualizar visitantes da taverna", e);
        }
        if (action == NpcProximityHysteresis.Action.IDLE) {
            return visitorChanged;
        }

        boolean stageAllowsNpcs = site.getStage().isActiveSettlement()
                || site.getStage() == ColonyStage.PIONEERS_ARRIVED
                || site.getStage() == ColonyStage.REBUILDING_HALL;

        if (action == NpcProximityHysteresis.Action.DESPAWN || !stageAllowsNpcs) {
            return enqueueTrackedSettlers(site) | visitorChanged;
        }

        // SPAWN or RETAIN: reconcile persisted UUIDs, bind colonists, refresh nameplates, then top up if needed.
        return reconcileAndPopulate(world, site, maxVisibleNpcs) | visitorChanged;
    }

    public void spawnCaravanArrival(World world, ColonySite dest, CaravanRecord caravan, List<PlayerRef> nearbyPlayers) {
        if (world == null || dest == null || caravan == null) {
            return;
        }
        world.execute(() -> {
            Store<EntityStore> store = world.getEntityStore().getStore();
            pruneTransient(world.getEntityStore());
            String role = resolveNativeRole(MERCHANT_ROLE_CANDIDATES, new String[]{"merchant", "trader", "kweebec", "feran"});
            if (role != null) {
                for (int i = 0; i < 2; i++) {
                    int sx = dest.getX() + 12 + (i * 2);
                    int sz = dest.getZ() + 6;
                    int sy = SettlementBuilder.resolveWalkableGroundY(world, dest, sx, sz, dest.getY());
                    SpawnedNpc spawned = spawnSingleNpc(store, role, sx + 0.5, sy, sz + 0.5);
                    if (spawned != null) {
                        transientEventNpcUuids.add(spawned.uuid());
                    }
                }
            }
            String notice = String.format(
                    Locale.US,
                    "[HyColonies] Caravana %s chegou em %s trazendo %.1f %s (lucro %.1f HyCoins)!",
                    caravan.getId(), dest.getName(), caravan.getQuantity(), caravan.getCommodity(), caravan.getProfitHyCoins()
            );
            for (PlayerRef player : nearbyPlayers) {
                player.sendMessage(Message.raw(notice));
            }
        });
    }

    public void spawnRaidWarband(World world, ColonySite target, ThreatEventRecord threat, List<PlayerRef> nearbyPlayers) {
        if (world == null || target == null || threat == null) {
            return;
        }
        world.execute(() -> {
            Store<EntityStore> store = world.getEntityStore().getStore();
            pruneTransient(world.getEntityStore());
            String role = resolveNativeRole(RAIDER_ROLE_CANDIDATES, new String[]{"trork", "skeleton", "outlander", "bandit"});
            if (role != null) {
                int count = threat.getSeverity() >= 40.0 ? 4 : 3;
                for (int i = 0; i < count; i++) {
                    double angle = (i * 2.0 * Math.PI) / count;
                    int sx = (int) Math.round(target.getX() + Math.cos(angle) * 18.0);
                    int sz = (int) Math.round(target.getZ() + Math.sin(angle) * 18.0);
                    int sy = SettlementBuilder.resolveWalkableGroundY(world, target, sx, sz, target.getY());
                    SpawnedNpc spawned = spawnSingleNpc(store, role, sx + 0.5, sy, sz + 0.5);
                    if (spawned != null) {
                        transientEventNpcUuids.add(spawned.uuid());
                    }
                }
            }
            String notice = String.format(
                    Locale.US,
                    "[HyColonies] ALERTA em %s: %s (severidade %.1f vs defesa %.1f) -> %s!",
                    target.getName(), threat.getThreatType(), threat.getSeverity(),
                    threat.getDefensePower() + threat.getAlliedReinforcements(),
                    threat.isRepelled() ? "REPELIDA" : "INVADIDA"
            );
            for (PlayerRef player : nearbyPlayers) {
                player.sendMessage(Message.raw(notice));
            }
        });
    }

    /**
     * Shutdown cleanup. Runs on the world thread when possible and removes by UUID lookup.
     * Tracked settler UUIDs stay on the site so a later restart can reconcile them instead of duplicating.
     */
    public void despawnTransientOnShutdown(World world) {
        if (world == null) {
            transientEventNpcUuids.clear();
            removalQueue.drain();
            return;
        }
        Runnable cleanup = () -> {
            EntityStore entityStore = world.getEntityStore();
            Store<EntityStore> store = entityStore.getStore();
            for (String uuid : removalQueue.drain()) {
                NpcRemovalTickSystem.removeResolved(store, entityStore, uuid);
            }
            for (String uuid : new ArrayList<>(transientEventNpcUuids)) {
                NpcRemovalTickSystem.removeResolved(store, entityStore, uuid);
            }
            transientEventNpcUuids.clear();
        };
        if (world.isInThread()) {
            cleanup.run();
        } else {
            world.execute(cleanup);
        }
    }

    private boolean enqueueTrackedSettlers(ColonySite site) {
        boolean changed = false;
        for (String uuid : new ArrayList<>(site.getSpawnedNpcUuids())) {
            removalQueue.enqueue(uuid);
        }
        // Clear live npcUuid pointers on colonist records; the colonist records themselves persist.
        for (ColonistRecord colonist : site.getColonists()) {
            if (colonist.getNpcUuid() != null) {
                colonist.setNpcUuid(null);
                changed = true;
            }
        }
        return changed;
    }

    private boolean reconcileAndPopulate(World world, ColonySite site, int maxVisibleNpcs) {
        EntityStore entityStore = world.getEntityStore();
        Store<EntityStore> store = entityStore.getStore();
        boolean changed = false;

        // 1. Prune dead npcUuid pointers on colonist records
        for (ColonistRecord colonist : site.getColonists()) {
            String linked = colonist.getNpcUuid();
            if (linked != null && !isLive(entityStore, linked)) {
                colonist.setNpcUuid(null);
                changed = true;
            }
        }

        // 2. Reconcile tracked settler UUIDs, bind any unlinked live NPC to a colonist, and refresh nameplates
        List<String> live = new ArrayList<>();
        Iterator<String> it = site.getSpawnedNpcUuids().iterator();
        while (it.hasNext()) {
            String uuid = it.next();
            Ref<EntityStore> ref = resolveLiveRef(entityStore, uuid);
            if (ref != null) {
                removalQueue.cancel(uuid);
                live.add(uuid);
                ColonistRecord linked = site.findColonistByNpcUuid(uuid)
                        .orElseGet(() -> findFirstUnlinkedColonist(site).orElse(null));
                if (linked != null) {
                    if (!uuid.equals(linked.getNpcUuid())) {
                        linked.setNpcUuid(uuid);
                        changed = true;
                    }
                    ColonistNameplateSync.applyNameplate(store, ref, linked);
                    ColonistAppearance.apply(store, ref, linked);
                }
            } else {
                it.remove();
                changed = true;
            }
        }

        int desired = Math.max(2, Math.min(Math.max(1, maxVisibleNpcs), Math.max(2, site.getEconomy().getTotalPopulation() / 2)));
        if (live.size() > desired) {
            for (int i = live.size() - 1; i >= desired; i--) {
                String extra = live.remove(i);
                removalQueue.enqueue(extra);
                site.removeSpawnedNpcUuid(extra);
                site.findColonistByNpcUuid(extra).ifPresent(c -> c.setNpcUuid(null));
                changed = true;
            }
        }

        if (live.size() >= desired) {
            return changed;
        }

        String role = null;
        try {
            NPCPlugin colonistRoles = NPCPlugin.get();
            if (colonistRoles != null && colonistRoles.getIndex(NativeColonistWalker.COLONIST_ROLE) >= 0) {
                role = NativeColonistWalker.COLONIST_ROLE;
            }
        } catch (RuntimeException ignored) {
            // fall back to native villager roles
        }
        if (role == null) {
            role = resolveNativeRole(SETTLER_ROLE_CANDIDATES, new String[]{"playertestmodel_v"});
        }
        if (role == null) {
            return changed;
        }

        int toSpawn = desired - live.size();
        for (int i = 0; i < toSpawn; i++) {
            int index = live.size() + i;
            int[] spot = com.hycolonies.core.movement.ColonistGroundResolver.pickSpawnSpot(site, index, desired);
            int sx = spot[0];
            int sz = spot[2];
            int sy = SettlementBuilder.resolveWalkableGroundY(world, site, sx, sz, spot[1] - 1);
            SpawnedNpc spawned = spawnSingleNpc(store, role, sx + 0.5, sy, sz + 0.5);
            if (spawned != null && site.addSpawnedNpcUuid(spawned.uuid())) {
                Optional<ColonistRecord> colonistOpt = findFirstUnlinkedColonist(site);
                if (colonistOpt.isPresent()) {
                    ColonistRecord colonist = colonistOpt.get();
                    colonist.setNpcUuid(spawned.uuid());
                    ColonistNameplateSync.applyNameplate(store, spawned.ref(), colonist);
                    ColonistAppearance.apply(store, spawned.ref(), colonist);
                }
                changed = true;
            }
        }
        return changed;
    }

    private boolean syncVisitors(World world, ColonySite site, NpcProximityHysteresis.Action action) {
        var tavern = site.getTavernState(false);
        if (tavern == null) {
            return false;
        }
        synchronized (site) {
            EntityStore es = world.getEntityStore();
            Store<EntityStore> store = es.getStore();
            boolean changed = false;
            Iterator<String> retired = tavern.retiredNpcUuids().iterator();
            while (retired.hasNext()) {
                String uuid = retired.next();
                if (resolveLiveRef(es, uuid) != null) {
                    removalQueue.enqueue(uuid);
                    retired.remove();
                    changed = true;
                }
            }
            boolean active = site.getStage().isActiveSettlement()
                    || site.getStage() == ColonyStage.PIONEERS_ARRIVED
                    || site.getStage() == ColonyStage.REBUILDING_HALL;
            for (var v : com.hycolonies.core.tavern.TavernVisitors.visitors(site)) {
                String uuid = v.getNpcUuid();
                Ref<EntityStore> ref = uuid == null ? null : resolveLiveRef(es, uuid);
                var seat = com.hycolonies.core.tavern.TavernVisitors.seatOf(site, v);
                if (!active || action == NpcProximityHysteresis.Action.DESPAWN || seat == null) {
                    if (uuid != null) {
                        if (ref != null) {
                            removalQueue.enqueue(uuid);
                        } else if (!tavern.retiredNpcUuids().contains(uuid)) {
                            tavern.retiredNpcUuids().add(uuid);
                        }
                        v.setNpcUuid(null);
                        changed = true;
                    }
                    continue;
                }
                if (action == NpcProximityHysteresis.Action.IDLE) {
                    continue;
                }
                if (ref == null) {
                    var chunk = world.getChunkStore().getChunkSectionReferenceAtBlock(seat.x(), seat.y(), seat.z());
                    if (chunk == null || !chunk.isValid()) {
                        continue;
                    }
                    // If an old entity still exists in an unloaded part of the world, remove it when it reappears.
                    if (uuid != null && !tavern.retiredNpcUuids().contains(uuid)) {
                        tavern.retiredNpcUuids().add(uuid);
                    }
                    SpawnedNpc spawned = spawnSingleNpc(store, NativeColonistWalker.COLONIST_ROLE,
                            seat.x() + 0.5, seat.y(), seat.z() + 0.5);
                    if (spawned == null) {
                        if (uuid != null) {
                            v.setNpcUuid(null);
                            changed = true;
                        }
                        continue;
                    }
                    ref = spawned.ref();
                    uuid = spawned.uuid();
                    v.setNpcUuid(uuid);
                    changed = true;
                    visitorAnimations.remove(uuid);
                }
                ColonistRecord look = new ColonistRecord(v.getId(), v.getName(), v.getRole(), 1, 1, v.getArrivedDay(), false);
                ColonistAppearance.apply(store, ref, look);
                String label = v.getName() + " • Visitante • Nv " + v.getLevel();
                var plate = store.getComponent(ref, com.hypixel.hytale.server.core.entity.nameplate.Nameplate.getComponentType());
                if (plate == null) {
                    store.putComponent(ref, com.hypixel.hytale.server.core.entity.nameplate.Nameplate.getComponentType(),
                            new com.hypixel.hytale.server.core.entity.nameplate.Nameplate(label));
                } else if (!label.equals(plate.getText())) {
                    plate.setText(label);
                }
                try {
                    var npc = store.getComponent(ref, com.hypixel.hytale.server.npc.components.NPCComponent.getComponentType());
                    if (npc != null) {
                        npc.setLeashPoint(new Vector3d(seat.x() + 0.5, seat.y(), seat.z() + 0.5));
                    }
                    var states = store.getComponent(ref, com.hypixel.hytale.server.npc.role.support.StateSupport.getComponentType());
                    if (states != null && !"Sit".equals(states.getStateName())) {
                        states.setState(ref, "Sit", null, store);
                    }
                } catch (RuntimeException ignored) {
                    // The mount or the sitting animation below still applies.
                }
                boolean mounted = BedMount.mountSeat(world, store, ref, seat.x(), seat.y(), seat.z());
                if (!mounted) {
                    var tc = store.getComponent(ref, com.hypixel.hytale.server.core.modules.entity.component.TransformComponent.getComponentType());
                    if (tc != null) {
                        Vector3d pos = tc.getPosition();
                        double dx = pos.x - (seat.x() + 0.5), dy = pos.y - seat.y(), dz = pos.z - (seat.z() + 0.5);
                        if (dx * dx + dy * dy + dz * dz > 0.25) {
                            tc.setPosition(new Vector3d(seat.x() + 0.5, seat.y() + 0.4, seat.z() + 0.5));
                        }
                    }
                    if (visitorAnimations.add(uuid)) {
                        try {
                            var msc = store.getComponent(ref, com.hypixel.hytale.server.core.entity.movement.MovementStatesComponent.getComponentType());
                            if (msc != null && msc.getMovementStates() != null) {
                                var ms = new com.hypixel.hytale.protocol.MovementStates(msc.getMovementStates());
                                ms.sitting = true;
                                ms.idle = true;
                                msc.setMovementStates(ms);
                            }
                            com.hypixel.hytale.server.core.entity.AnimationUtils.playAnimation(
                                    ref, com.hypixel.hytale.protocol.AnimationSlot.Status, "Sit", store);
                        } catch (RuntimeException ignored) {
                            // Sitting is visual only.
                        }
                    }
                }
            }
            return changed;
        }
    }

    private final java.util.Set<String> visitorAnimations = new java.util.HashSet<>();

    private Optional<ColonistRecord> findFirstUnlinkedColonist(ColonySite site) {
        for (ColonistRecord colonist : site.getColonists()) {
            if (colonist.getNpcUuid() == null || colonist.getNpcUuid().isBlank()) {
                return Optional.of(colonist);
            }
        }
        return Optional.empty();
    }

    private Ref<EntityStore> resolveLiveRef(EntityStore entityStore, String raw) {
        try {
            Ref<EntityStore> ref = entityStore.getRefFromUUID(UUID.fromString(raw));
            return (ref != null && ref.isValid()) ? ref : null;
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private boolean isLive(EntityStore entityStore, String raw) {
        return resolveLiveRef(entityStore, raw) != null;
    }

    private SpawnedNpc spawnSingleNpc(Store<EntityStore> store, String roleName, double x, double y, double z) {
        try {
            NPCPlugin npcPlugin = NPCPlugin.get();
            if (npcPlugin == null || npcPlugin.getIndex(roleName) < 0) {
                return null;
            }
            Pair<Ref<EntityStore>, INonPlayerCharacter> pair = npcPlugin.spawnNPC(
                    store,
                    roleName,
                    null,
                    new Vector3d(x, y, z),
                    Rotation3f.ZERO
            );
            if (pair == null || pair.left() == null || !pair.left().isValid()) {
                return null;
            }
            UUIDComponent uuidComponent = store.getComponent(pair.left(), UUIDComponent.getComponentType());
            if (uuidComponent == null || uuidComponent.getUuid() == null) {
                return null;
            }
            return new SpawnedNpc(pair.left(), uuidComponent.getUuid().toString());
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private String resolveNativeRole(String[] preferred, String[] keywords) {
        NPCPlugin npcPlugin = NPCPlugin.get();
        if (npcPlugin == null) {
            return null;
        }
        for (String candidate : preferred) {
            if (isValidRole(npcPlugin, candidate)) {
                return candidate;
            }
        }
        List<String> templates = npcPlugin.getRoleTemplateNames(false);
        if (templates == null || templates.isEmpty()) {
            return null;
        }
        for (String kw : keywords) {
            for (String role : templates) {
                if (role != null && role.toLowerCase(Locale.ROOT).contains(kw) && isValidRole(npcPlugin, role)) {
                    return role;
                }
            }
        }
        if (preferred == SETTLER_ROLE_CANDIDATES) {
            return null;
        }
        for (String role : templates) {
            if (isValidRole(npcPlugin, role)) {
                return role;
            }
        }
        return null;
    }

    private static boolean isValidRole(NPCPlugin npcPlugin, String role) {
        return role != null && npcPlugin.getIndex(role) >= 0;
    }

    private void pruneTransient(EntityStore entityStore) {
        transientEventNpcUuids.removeIf(uuid -> !isLive(entityStore, uuid));
        while (transientEventNpcUuids.size() > 16) {
            String oldest = transientEventNpcUuids.remove(0);
            removalQueue.enqueue(oldest);
        }
    }
}
