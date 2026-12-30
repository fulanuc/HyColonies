package com.hycolonies.hytale;

import com.hypixel.hytale.builtin.mounts.BlockMountComponent;
import com.hypixel.hytale.builtin.mounts.MountedComponent;
import com.hypixel.hytale.component.AddReason;
import com.hypixel.hytale.component.Holder;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.protocol.MovementControllerType;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.mountpoints.BlockMountPoint;
import com.hypixel.hytale.server.core.modules.block.BlockModule;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockComponentSection;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.joml.Vector3i;

/**
 * Puts an NPC into a bed the same way the player bed interaction does:
 * {@code BlockMountAPI} seats the entity on the bed mount point, which sets position and yaw
 * and uses {@link MovementControllerType#Bed}. That API needs a command buffer, so this repeats
 * the same steps against the world-thread {@link Store}.
 */
public final class BedMount {

    private BedMount() {
    }

    public static boolean mount(World world, Store<EntityStore> store, Ref<EntityStore> entity, int x, int y, int z) {
        return mount(world, store, entity, x, y, z, false);
    }

    /** Seats a tavern visitor on a native chair, stool or bench. */
    public static boolean mountSeat(World world, Store<EntityStore> store, Ref<EntityStore> entity, int x, int y, int z) {
        return mount(world, store, entity, x, y, z, true);
    }

    private static boolean mount(World world, Store<EntityStore> store, Ref<EntityStore> entity, int x, int y, int z, boolean seat) {
        if (world == null || store == null || entity == null || !entity.isValid()) {
            return false;
        }
        try {
            if (store.getComponent(entity, MountedComponent.getComponentType()) != null) {
                return true;
            }
            ChunkStore chunkStore = world.getChunkStore();
            Store<ChunkStore> chunk = chunkStore.getStore();
            Ref<ChunkStore> sectionRef = chunkStore.getChunkSectionReferenceAtBlock(x, y, z);
            if (sectionRef == null || !sectionRef.isValid()) {
                return false;
            }
            BlockComponentSection components = chunk.getComponent(sectionRef, BlockComponentSection.getComponentType());
            BlockSection section = chunk.getComponent(sectionRef, BlockSection.getComponentType());
            if (components == null || section == null) {
                return false;
            }
            BlockType blockType = BlockType.getAssetMap().getAsset(section.get(x, y, z));
            if (blockType == null || (seat ? blockType.getSeats() == null : blockType.getBeds() == null)) {
                return false;
            }
            MovementControllerType controller = seat ? MovementControllerType.Seat : MovementControllerType.Bed;
            int rotationIndex = section.getRotationIndex(x, y, z);
            int blockIndex = ChunkUtil.indexBlock(x, y, z);
            Ref<ChunkStore> blockRef = components.getBlockReference(blockIndex);
            if (blockRef == null || !blockRef.isValid()) {
                Holder<ChunkStore> holder = ChunkStore.REGISTRY.newHolder();
                holder.putComponent(BlockModule.BlockStateInfo.getComponentType(), new BlockModule.BlockStateInfo(blockIndex, sectionRef));
                blockRef = chunk.addEntity(holder, AddReason.SPAWN, chunk.getParent(sectionRef));
                if (blockRef == null || !blockRef.isValid()) {
                    return false;
                }
            }
            Vector3i target = new Vector3i(x, y, z);
            BlockMountPoint[] points = (seat ? blockType.getSeats() : blockType.getBeds()).getRotated(rotationIndex);
            BlockMountComponent mount = chunk.getComponent(blockRef, BlockMountComponent.getComponentType());
            if (mount == null) {
                mount = new BlockMountComponent(controller, target, blockType, rotationIndex);
                chunk.addComponent(blockRef, BlockMountComponent.getComponentType(), mount);
            }
            if (points == null || points.length == 0) {
                return false;
            }
            BlockMountPoint picked = mount.findAvailableSeat(target, points, new Vector3d(x + 0.5, y + 0.5, z + 0.5));
            if (picked == null) {
                return false;
            }
            TransformComponent transform = store.getComponent(entity, TransformComponent.getComponentType());
            if (transform != null) {
                transform.setPosition(picked.computeWorldSpacePosition(mount.getBlockPos()));
                Rotation3f rotation = picked.computeRotationEuler(mount.getExpectedRotation());
                transform.setRotation(rotation);
            }
            store.addComponent(entity, MountedComponent.getComponentType(),
                    MountedComponent.forBlock(blockRef, new Vector3f(), controller));
            mount.putSeatedEntity(picked, entity);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static void dismount(Store<EntityStore> store, Ref<EntityStore> entity) {
        if (store == null || entity == null || !entity.isValid()) {
            return;
        }
        try {
            store.removeComponentIfExists(entity, MountedComponent.getComponentType());
        } catch (RuntimeException ignored) {
            // already awake
        }
    }
}
