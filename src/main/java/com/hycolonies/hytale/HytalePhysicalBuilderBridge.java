package com.hycolonies.hytale;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.building.BlockFacing;
import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.BuildingManager;
import com.hycolonies.core.building.PhysicalBuilderEngine;
import com.hycolonies.core.building.StoredItemEntry;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.colonist.NightGatheringPlanner;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.protocol.AnimationSlot;
import com.hypixel.hytale.server.core.entity.AnimationUtils;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.time.WorldTimeResource;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.chunk.section.ChunkLightData;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3d;

import java.util.List;
import java.util.UUID;

/**
 * Live Hytale 0.8.3 adapter for {@link PhysicalBuilderEngine}.
 *
 * <p>Movement/animation approach (cleanly isolated behind {@link PhysicalBuilderEngine.BuilderNpcMotor}):
 * Hytale 0.8.3's server-side NPC steering is driven by Role JSON assets rather than a direct
 * imperative walk-to-block API, so we use smooth terrain-snapped step-approach via
 * {@link TransformComponent#setPosition} / {@link TransformComponent#setRotation} toward each
 * target block, combined with {@link AnimationUtils#playAnimation} ({@link AnimationSlot#Action})
 * and {@code BlockOperations.spawnBlockParticles}.</p>
 */
public final class HytalePhysicalBuilderBridge
        implements PhysicalBuilderEngine.BuilderWorldAdapter, PhysicalBuilderEngine.BuilderNpcMotor {

    private final World world;
    private final SettlementBuilder settlementBuilder;
    private final BuildingManager.BlockReader blockReader;
    private final NativeColonistWalker nativeWalker;

    public HytalePhysicalBuilderBridge(World world, SettlementBuilder settlementBuilder) {
        this(world, settlementBuilder, null);
    }

    /**
     * @param nativeWalker shared native-pathfinding walker, or null to keep the legacy step movement
     */
    public HytalePhysicalBuilderBridge(World world, SettlementBuilder settlementBuilder, NativeColonistWalker nativeWalker) {
        this.world = world;
        this.settlementBuilder = settlementBuilder;
        this.blockReader = SettlementBuilder.createWorldBlockReader(world);
        this.nativeWalker = nativeWalker;
    }

    private NativeColonistWalker.WalkStatus nativeWalk(ColonySite site, ColonistRecord builder, double x, double y, double z, double reach) {
        if (nativeWalker == null || builder == null || builder.getNpcUuid() == null) {
            return NativeColonistWalker.WalkStatus.NEEDS_FALLBACK;
        }
        return nativeWalker.walkTo(site, builder.getNpcUuid(), x, y, z, reach);
    }

    /**
     * Checks whether the Hytale world is currently in night-time via {@link WorldTimeResource}.
     */
    public static boolean isWorldNightTime(World world) {
        if (world == null) {
            return false;
        }
        try {
            Store<EntityStore> store = world.getEntityStore().getStore();
            WorldTimeResource time = store.getResource(WorldTimeResource.getResourceType());
            if (time == null) {
                return false;
            }
            if (time.getSunlightFactor() < 0.35) {
                return true;
            }
            int hour = time.getCurrentHour();
            return hour < 6 || hour >= 20;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    @Override
    public boolean isNightTime() {
        return isWorldNightTime(world);
    }

    @Override
    public int getBlockLightLevel(int x, int y, int z) {
        if (world == null) {
            return 0;
        }
        try {
            ChunkStore chunkStore = world.getChunkStore();
            Ref<ChunkStore> sectionRef = chunkStore.getChunkSectionReferenceAtBlock(x, y, z);
            if (sectionRef == null || !sectionRef.isValid()) {
                return 0;
            }
            BlockSection section = chunkStore.getStore().getComponent(sectionRef, BlockSection.getComponentType());
            if (section == null) {
                return 0;
            }
            int lx = x & ChunkUtil.SIZE_MASK;
            int ly = y & ChunkUtil.SIZE_MASK;
            int lz = z & ChunkUtil.SIZE_MASK;
            int best = 0;
            if (section.hasLocalLight()) {
                ChunkLightData local = section.getLocalLight();
                if (local != null && !local.isEmpty()) {
                    best = Math.max(best, local.getBlockLightIntensity(lx, ly, lz) & 0xFF);
                }
            }
            if (section.hasGlobalLight()) {
                ChunkLightData global = section.getGlobalLight();
                if (global != null && !global.isEmpty()) {
                    best = Math.max(best, global.getBlockLightIntensity(lx, ly, lz) & 0xFF);
                }
            }
            return best;
        } catch (RuntimeException ignored) {
            return 0;
        }
    }

    @Override
    public String getBlockId(int x, int y, int z) {
        return blockReader.getBlockId(x, y, z);
    }

    @Override
    public List<StoredItemEntry> extractAndClearContainer(int x, int y, int z) {
        return HytaleWarehouseChestBridge.extractAndClearContainer(world, x, y, z);
    }

    @Override
    public String resolveBlockItemId(String blockId) {
        return SettlementBuilder.resolveBlockItemId(blockId);
    }

    @Override
    public boolean breakBlock(int x, int y, int z) {
        return settlementBuilder.breakSingleBlock(world, x, y, z);
    }

    @Override
    public boolean placeBlueprintBlock(int x, int y, int z, BlueprintMaterial material) {
        return settlementBuilder.placeSingleBlueprintBlock(world, x, y, z, material);
    }

    @Override
    public boolean placeBlueprintBlock(int x, int y, int z, BlueprintMaterial material, BlockFacing facing) {
        return settlementBuilder.placeSingleBlueprintBlock(world, x, y, z, material, facing);
    }

    @Override
    public boolean isBuilderNpcLoaded(ColonySite site, ColonistRecord builder) {
        return resolveBuilderRef(builder) != null;
    }

    @Override
    public boolean moveStepToward(
            ColonySite site,
            ColonistRecord builder,
            double targetX,
            double targetY,
            double targetZ,
            double stepDistance
    ) {
        Ref<EntityStore> ref = resolveBuilderRef(builder);
        if (ref == null) {
            return false;
        }
        NativeColonistWalker.WalkStatus nativeStatus = nativeWalk(site, builder, targetX, targetY, targetZ,
                PhysicalBuilderEngine.WORK_REACH_BLOCKS);
        if (nativeStatus == NativeColonistWalker.WalkStatus.ARRIVED) {
            return true;
        }
        if (nativeStatus == NativeColonistWalker.WalkStatus.WALKING) {
            return false;
        }
        Store<EntityStore> store = world.getEntityStore().getStore();
        TransformComponent tc = store.getComponent(ref, TransformComponent.getComponentType());
        if (tc == null) {
            return false;
        }
        Vector3d pos = tc.getPosition();
        double dx = targetX - pos.x;
        double dz = targetZ - pos.z;
        double horizDist = Math.sqrt(dx * dx + dz * dz);

        float yaw = NightGatheringPlanner.yawFacing(pos.x, pos.z, targetX, targetZ);
        tc.setRotation(new Rotation3f(0.0f, yaw, 0.0f));

        if (horizDist <= PhysicalBuilderEngine.WORK_REACH_BLOCKS) {
            return true;
        }

        double step = Math.min(Math.max(0.5, stepDistance), horizDist - 1.5);
        // After the native path gives up, a slope or a doorway can keep the step in place.
        // If the builder is already close, finish the approach onto the target instead of nudging.
        if (horizDist <= 6.0) {
            step = Math.max(step, horizDist - 1.0);
        }
        double nx = pos.x + (dx / horizDist) * step;
        double nz = pos.z + (dz / horizDist) * step;
        int standY = SettlementBuilder.resolveWalkableGroundY(world, site, (int) Math.floor(nx), (int) Math.floor(nz), (int) Math.floor(pos.y) - 1);
        if (Math.abs(standY - pos.y) > 2.5 && Math.abs(targetY - pos.y) <= 2.5) {
            standY = (int) Math.round(targetY);
        }
        tc.setPosition(new Vector3d(nx, standY, nz));

        double newDx = targetX - nx;
        double newDz = targetZ - nz;
        return Math.sqrt(newDx * newDx + newDz * newDz) <= PhysicalBuilderEngine.WORK_REACH_BLOCKS;
    }

    @Override
    public void faceAndSwing(
            ColonySite site,
            ColonistRecord builder,
            int blockX,
            int blockY,
            int blockZ,
            boolean breaking
    ) {
        Ref<EntityStore> ref = resolveBuilderRef(builder);
        if (ref == null) {
            return;
        }
        Store<EntityStore> store = world.getEntityStore().getStore();
        TransformComponent tc = store.getComponent(ref, TransformComponent.getComponentType());
        if (tc != null) {
            Vector3d pos = tc.getPosition();
            float yaw = NightGatheringPlanner.yawFacing(pos.x, pos.z, blockX + 0.5, blockZ + 0.5);
            tc.setRotation(new Rotation3f(0.0f, yaw, 0.0f));
        }
        try {
            AnimationUtils.playAnimation(ref, AnimationSlot.Action, breaking ? "Swing" : "Interact", store);
        } catch (RuntimeException ignored) {
            // Animation name may vary per NPC model; safe best-effort
        }
    }

    @Override
    public void idleAtSafeSpot(ColonySite site, ColonistRecord builder, double safeX, double safeY, double safeZ) {
        NativeColonistWalker.WalkStatus nativeStatus = nativeWalk(site, builder, safeX, safeY, safeZ, 1.8);
        if (nativeStatus == NativeColonistWalker.WalkStatus.ARRIVED
                || nativeStatus == NativeColonistWalker.WalkStatus.WALKING) {
            return;
        }
        moveStepToward(site, builder, safeX, safeY, safeZ, PhysicalBuilderEngine.DEFAULT_STEP_DISTANCE);
    }

    private Ref<EntityStore> resolveBuilderRef(ColonistRecord builder) {
        if (world == null || builder == null || builder.getNpcUuid() == null || builder.getNpcUuid().isBlank()) {
            return null;
        }
        try {
            UUID uuid = UUID.fromString(builder.getNpcUuid());
            Ref<EntityStore> ref = world.getEntityStore().getRefFromUUID(uuid);
            return (ref != null && ref.isValid()) ? ref : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }
}
