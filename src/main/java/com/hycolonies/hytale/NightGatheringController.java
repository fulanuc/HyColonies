package com.hycolonies.hytale;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.building.BuildingManager;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.colonist.NightGatheringPlanner;
import com.hypixel.hytale.assetstore.map.BlockTypeAssetMap;
import com.hypixel.hytale.assetstore.map.IndexedLookupTableAssetMap;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.protocol.AnimationSlot;
import com.hypixel.hytale.protocol.MovementStates;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.cosmetics.EmoteAsset;
import com.hypixel.hytale.server.core.entity.AnimationUtils;
import com.hypixel.hytale.server.core.entity.movement.MovementStatesComponent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Physical Hytale 0.8.3 controller for night-time campfire gatherings near players.
 *
 * <p>Uses Hytale 0.8.3's native {@link MovementStates#sitting} flag on
 * {@link MovementStatesComponent} together with runtime-resolved native sit emote from
 * {@link EmoteAsset#getAssetMap()} (falling back to {@code "Sit"} / {@code "Idle"} via
 * {@link AnimationUtils#playAnimation}). At dawn, clears {@code sitting} and stops the emote so
 * colonists stand up and return to work.</p>
 */
public class NightGatheringController {

    private final Map<String, Set<String>> seatedNpcUuidsByColony = new HashMap<>();
    private final Map<String, Map<String, double[]>> dawnReturnByColony = new HashMap<>();
    private final Set<String> returningNpcUuids = new HashSet<>();
    private NativeColonistWalker nativeWalker;
    private String cachedSitEmoteId;

    public void setNativeWalker(NativeColonistWalker nativeWalker) {
        this.nativeWalker = nativeWalker;
    }

    private boolean nativeEnabled() {
        return nativeWalker != null && nativeWalker.isEnabled();
    }
    private boolean sitEmoteResolved;

    /**
     * Ticks night gathering for a single colony on the live {@link World} thread.
     *
     * @param activelyWorkingColonistIds colonist IDs currently working (e.g. Builder on a lit site)
     */
    public void tickColonyOnWorldThread(
            World world,
            ColonySite site,
            HyColoniesConfig config,
            Set<String> activelyWorkingColonistIds
    ) {
        if (world == null || site == null || config == null) {
            return;
        }
        boolean night = HytalePhysicalBuilderBridge.isWorldNightTime(world);
        if (!config.nightGatheringEnabled || !night) {
            if (site.isNightGatheringActive() || seatedNpcUuidsByColony.containsKey(site.getId())) {
                standUpColony(world, site);
            }
            tickDawnReturn(world, site);
            return;
        }

        BuildingManager.BlockReader reader = SettlementBuilder.createWorldBlockReader(world);
        int[] fire = NightGatheringPlanner.findCampfireOrigin(site, reader);
        List<NightGatheringPlanner.SeatCandidate> seats = scanSeatsWithNativeMountPoints(
                fire[0], fire[1], fire[2], NightGatheringPlanner.DEFAULT_SEAT_SCAN_RADIUS, reader);

        List<NightGatheringPlanner.GatheringSlot> plan = NightGatheringPlanner.planGathering(
                site,
                fire[0], fire[1], fire[2],
                seats,
                activelyWorkingColonistIds,
                config.nightGatheringRingSpacing,
                config.nightGatheringMaxRings
        );
        plan = keepValidGatheringSpots(world, site, reader, fire, plan);

        String sitAnim = resolveSitEmoteId();
        EntityStore entityStore = world.getEntityStore();
        Store<EntityStore> store = entityStore.getStore();
        Set<String> nowSeated = new HashSet<>();

        for (NightGatheringPlanner.GatheringSlot slot : plan) {
            ColonistRecord colonist = site.findColonist(slot.colonistId()).orElse(null);
            if (colonist == null || colonist.getNpcUuid() == null || colonist.getNpcUuid().isBlank()) {
                continue;
            }
            Ref<EntityStore> ref = resolveRef(entityStore, colonist.getNpcUuid());
            if (ref == null) {
                continue;
            }
            TransformComponent tc = store.getComponent(ref, TransformComponent.getComponentType());
            if (tc == null) {
                continue;
            }
            Vector3d pos = tc.getPosition();
            double dx = slot.x() - pos.x;
            double dz = slot.z() - pos.z;
            double dist = Math.sqrt(dx * dx + dz * dz);

            if (nativeEnabled()) {
                nativeWalker.ensureColonistRole(ref);
                if (dist > 1.2) {
                    nativeWalker.setRoleState(colonist.getNpcUuid(), "Idle");
                }
                dawnReturnByColony.computeIfAbsent(site.getId(), k -> new HashMap<>())
                        .putIfAbsent(colonist.getNpcUuid(), new double[]{pos.x, pos.y, pos.z});
                returningNpcUuids.remove(colonist.getNpcUuid());
            }
            if (dist > 1.2 && nativeEnabled()) {
                NativeColonistWalker.WalkStatus st = nativeWalker.walkTo(site, colonist.getNpcUuid(),
                        slot.x(), slot.y(), slot.z(), 1.2);
                if (st == NativeColonistWalker.WalkStatus.NEEDS_FALLBACK) {
                    slideToward(world, site, tc, pos, slot.x(), slot.z(), dist);
                }
            } else if (dist > 1.2) {
                double step = Math.min(2.5, dist);
                double nx = pos.x + (dx / dist) * step;
                double nz = pos.z + (dz / dist) * step;
                int sy = SettlementBuilder.resolveWalkableGroundY(world, site, (int) Math.floor(nx), (int) Math.floor(nz), site.getY());
                tc.setPosition(new Vector3d(nx, sy, nz));
                float moveYaw = NightGatheringPlanner.yawFacing(pos.x, pos.z, slot.x(), slot.z());
                tc.setRotation(new Rotation3f(0.0f, moveYaw, 0.0f));
            } else {
                double seatY = slot.seatKind() == NightGatheringPlanner.SeatKind.GROUND_RING
                        ? SettlementBuilder.resolveWalkableGroundY(world, site, (int) Math.floor(slot.x()), (int) Math.floor(slot.z()), site.getY())
                        : slot.y();
                tc.setPosition(new Vector3d(slot.x(), seatY, slot.z()));
                tc.setRotation(new Rotation3f(0.0f, slot.yawRadians(), 0.0f));
                applySittingState(store, ref, sitAnim);
                if (nativeEnabled()) {
                    nativeWalker.setRoleState(colonist.getNpcUuid(), "Sit");
                }
                nowSeated.add(colonist.getNpcUuid());
            }
        }

        // Release any colonist that was seated previously (e.g. Builder whose site just got lit!)
        Set<String> prev = seatedNpcUuidsByColony.get(site.getId());
        if (prev != null) {
            for (String oldUuid : prev) {
                if (!nowSeated.contains(oldUuid)) {
                    Ref<EntityStore> ref = resolveRef(entityStore, oldUuid);
                    if (ref != null) {
                        clearSittingState(store, ref);
                    }
                }
            }
        }
        seatedNpcUuidsByColony.put(site.getId(), nowSeated);
        site.setNightGatheringActive(true);
    }


    private static List<NightGatheringPlanner.GatheringSlot> keepValidGatheringSpots(
            World world, ColonySite site, BuildingManager.BlockReader reader, int[] fire,
            List<NightGatheringPlanner.GatheringSlot> plan) {
        com.hycolonies.core.colonist.GatheringGround.Probe probe = new com.hycolonies.core.colonist.GatheringGround.Probe() {
            @Override public String blockId(int x, int y, int z) {
                return reader.getBlockId(x, y, z);
            }
            @Override public boolean fluid(int x, int y, int z) {
                return SettlementBuilder.hasFluid(world, x, y, z);
            }
        };
        List<NightGatheringPlanner.GatheringSlot> kept = new ArrayList<>();
        List<NightGatheringPlanner.GatheringSlot> rejected = new ArrayList<>();
        for (NightGatheringPlanner.GatheringSlot slot : plan) {
            int gy = SettlementBuilder.resolveWalkableGroundY(world, site,
                    (int) Math.floor(slot.x()), (int) Math.floor(slot.z()), fire[1]);
            if (com.hycolonies.core.colonist.GatheringGround.validSpot(
                    probe, site, fire[0], fire[1], fire[2], slot.x(), gy, slot.z())) {
                kept.add(slot);
            } else {
                rejected.add(slot);
            }
        }
        if (rejected.isEmpty()) {
            return kept;
        }
        List<double[]> fallback = com.hycolonies.core.colonist.GatheringGround.fallbackSpots(probe, site, fire[0], fire[1], fire[2]);
        int fi = 0;
        for (NightGatheringPlanner.GatheringSlot slot : rejected) {
            if (fi >= fallback.size()) {
                break;
            }
            double[] p = fallback.get(fi++);
            kept.add(new NightGatheringPlanner.GatheringSlot(
                    slot.colonistId(), p[0], p[1], p[2],
                    NightGatheringPlanner.yawFacing(p[0], p[2], fire[0] + 0.5, fire[2] + 0.5),
                    NightGatheringPlanner.SeatKind.GROUND_RING, 0));
        }
        return kept;
    }

    public void standUpColony(World world, ColonySite site) {
        if (site == null) {
            return;
        }
        Set<String> prev = seatedNpcUuidsByColony.remove(site.getId());
        if (world != null && prev != null && !prev.isEmpty()) {
            EntityStore entityStore = world.getEntityStore();
            Store<EntityStore> store = entityStore.getStore();
            for (String uuid : prev) {
                Ref<EntityStore> ref = resolveRef(entityStore, uuid);
                if (ref != null) {
                    clearSittingState(store, ref);
                    if (nativeEnabled()) {
                        nativeWalker.setRoleState(uuid, "Idle");
                    }
                }
            }
        }
        Map<String, double[]> returns = dawnReturnByColony.get(site.getId());
        if (returns != null && nativeEnabled()) {
            returningNpcUuids.addAll(returns.keySet());
        }
        site.setNightGatheringActive(false);
    }

    private void applySittingState(Store<EntityStore> store, Ref<EntityStore> ref, String sitAnim) {
        try {
            MovementStatesComponent msc = store.getComponent(ref, MovementStatesComponent.getComponentType());
            if (msc != null && msc.getMovementStates() != null) {
                MovementStates ms = new MovementStates(msc.getMovementStates());
                ms.sitting = true;
                ms.idle = true;
                ms.walking = false;
                ms.running = false;
                msc.setMovementStates(ms);
            }
        } catch (RuntimeException ignored) {
            // Component may not be present on all NPC archetypes
        }
        try {
            AnimationUtils.playAnimation(ref, AnimationSlot.Emote, sitAnim, store);
        } catch (RuntimeException ignored) {
            // Best-effort emote animation
        }
        // Player-model colonists ignore the sitting flag the same way sleeping ignored the sleep flag.
        // Status "Sit" is the pose the model set already uses for a seated body; standing stays the fallback
        // if the animation is missing.
        try {
            AnimationUtils.playAnimation(ref, AnimationSlot.Status, "Sit", store);
        } catch (RuntimeException ignored) {
            // Model without a Sit set keeps the sitting flag and the emote.
        }
    }

    private void clearSittingState(Store<EntityStore> store, Ref<EntityStore> ref) {
        try {
            MovementStatesComponent msc = store.getComponent(ref, MovementStatesComponent.getComponentType());
            if (msc != null && msc.getMovementStates() != null) {
                MovementStates ms = new MovementStates(msc.getMovementStates());
                ms.sitting = false;
                msc.setMovementStates(ms);
            }
        } catch (RuntimeException ignored) {
            // ignore
        }
        try {
            AnimationUtils.stopAnimation(ref, AnimationSlot.Emote, store);
        } catch (RuntimeException ignored) {
            // ignore
        }
    }

    /**
     * Resolves any native sit emote from {@link EmoteAsset#getAssetMap()} at runtime,
     * falling back to {@code "Sit"} (and native {@link MovementStates#sitting}).
     */
    public String resolveSitEmoteId() {
        if (sitEmoteResolved) {
            return cachedSitEmoteId;
        }
        sitEmoteResolved = true;
        try {
            IndexedLookupTableAssetMap<String, EmoteAsset> map = EmoteAsset.getAssetMap();
            if (map != null) {
                if (map.getAssetMap().containsKey("SitGround")) {
                    cachedSitEmoteId = "SitGround";
                    return cachedSitEmoteId;
                }
                for (String key : map.getAssetMap().keySet()) {
                    if (key != null && key.toLowerCase(Locale.ROOT).contains("sit")) {
                        cachedSitEmoteId = key;
                        return cachedSitEmoteId;
                    }
                }
            }
        } catch (RuntimeException ignored) {
            // Fallback below
        }
        cachedSitEmoteId = "Sit";
        return cachedSitEmoteId;
    }

    /**
     * Combines Hytale 0.8.3 native {@link BlockType#getSeats()} detection with keyword seat classification.
     */
    private static List<NightGatheringPlanner.SeatCandidate> scanSeatsWithNativeMountPoints(
            int fireX, int fireY, int fireZ, int radius, BuildingManager.BlockReader reader
    ) {
        List<NightGatheringPlanner.SeatCandidate> seats = new ArrayList<>();
        BlockTypeAssetMap<String, BlockType> assetMap = null;
        try {
            assetMap = BlockType.getAssetMap();
        } catch (RuntimeException ignored) {
            // pure/offline fallback
        }
        int r = Math.max(2, radius);
        for (int dy = -1; dy <= 1; dy++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dx = -r; dx <= r; dx++) {
                    if ((dx == 0 && dz == 0) || dx * dx + dz * dz > r * r) {
                        continue;
                    }
                    int wx = fireX + dx;
                    int wy = fireY + dy;
                    int wz = fireZ + dz;
                    String blockId = reader.getBlockId(wx, wy, wz);
                    if (blockId == null || blockId.isBlank() || "Empty".equalsIgnoreCase(blockId)) {
                        continue;
                    }
                    NightGatheringPlanner.SeatKind kind = null;
                    if (assetMap != null) {
                        BlockType bt = assetMap.getAsset(blockId);
                        if (bt != null && bt.getSeats() != null) {
                            kind = NightGatheringPlanner.SeatKind.CHAIR_OR_BENCH;
                        }
                    }
                    if (kind == null) {
                        kind = NightGatheringPlanner.classifySeatBlock(blockId);
                    }
                    if (kind != null) {
                        seats.add(new NightGatheringPlanner.SeatCandidate(wx, wy, wz, kind, blockId));
                    }
                }
            }
        }
        return seats;
    }

    private static void slideToward(World world, ColonySite site, TransformComponent tc, Vector3d pos, double tx, double tz, double dist) {
        double dx = tx - pos.x;
        double dz = tz - pos.z;
        double step = Math.min(2.5, dist);
        double nx = pos.x + (dx / dist) * step;
        double nz = pos.z + (dz / dist) * step;
        int sy = SettlementBuilder.resolveWalkableGroundY(world, site, (int) Math.floor(nx), (int) Math.floor(nz), site != null ? site.getY() : (int) Math.floor(pos.y));
        tc.setPosition(new Vector3d(nx, sy, nz));
        float moveYaw = NightGatheringPlanner.yawFacing(pos.x, pos.z, tx, tz);
        tc.setRotation(new Rotation3f(0.0f, moveYaw, 0.0f));
    }

    /** At dawn, colonists that gathered walk back (native pathfinding) to where they were before night. */
    private void tickDawnReturn(World world, ColonySite site) {
        Map<String, double[]> returns = dawnReturnByColony.get(site.getId());
        if (returns == null || returns.isEmpty() || world == null || !nativeEnabled()) {
            if (returns != null && !nativeEnabled()) {
                dawnReturnByColony.remove(site.getId());
            }
            return;
        }
        Iterator<Map.Entry<String, double[]>> it = returns.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, double[]> e = it.next();
            if (!returningNpcUuids.contains(e.getKey())) {
                continue;
            }
            double[] target = e.getValue();
            NativeColonistWalker.WalkStatus st = nativeWalker.walkTo(site, e.getKey(), target[0], target[1], target[2], 1.5);
            if (st != NativeColonistWalker.WalkStatus.WALKING) {
                if (st == NativeColonistWalker.WalkStatus.ARRIVED) {
                    nativeWalker.holdPosition(e.getKey());
                }
                returningNpcUuids.remove(e.getKey());
                it.remove();
            }
        }
        if (returns.isEmpty()) {
            dawnReturnByColony.remove(site.getId());
        }
    }

    private static Ref<EntityStore> resolveRef(EntityStore entityStore, String uuidStr) {
        try {
            Ref<EntityStore> ref = entityStore.getRefFromUUID(UUID.fromString(uuidStr));
            return (ref != null && ref.isValid()) ? ref : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }
}
