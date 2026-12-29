package com.hycolonies.hytale;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.protocol.ClientCameraView;
import com.hypixel.hytale.protocol.Direction;
import com.hypixel.hytale.protocol.MouseInputTargetType;
import com.hypixel.hytale.protocol.MouseInputType;
import com.hypixel.hytale.protocol.MovementForceRotationType;
import com.hypixel.hytale.protocol.Position;
import com.hypixel.hytale.protocol.PositionDistanceOffsetType;
import com.hypixel.hytale.protocol.RotationType;
import com.hypixel.hytale.protocol.ServerCameraSettings;
import com.hypixel.hytale.protocol.packets.camera.SetServerCamera;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.entity.entities.player.CameraManager;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3f;

import java.util.function.IntPredicate;

/**
 * Configures the top-down ("bird's-eye") camera for grid-anchor colony placement,
 * clamps camera height below cavern ceilings to allow dwarven/underground colonies without X-ray,
 * and restores the player's normal first/third-person view afterwards.
 */
public final class BirdEyeCameraRig {

    /** Default overhead pull-back distance in blocks when no City Cane tier overrides it. */
    public static final float OVERHEAD_DISTANCE = 32.0f;
    /** Minimum safe overhead distance inside low underground caverns. */
    public static final float MIN_CAVERN_HEIGHT = 4.0f;
    public static final float MIN_DISTANCE = 16.0f;
    public static final float MAX_DISTANCE = 64.0f;
    /** Straight-down pitch (-90 degrees in radians). */
    public static final float DOWNWARD_PITCH = (float) (-Math.PI / 2.0);

    private BirdEyeCameraRig() {
    }

    public static float clampDistance(float distance) {
        if (Float.isNaN(distance)) {
            return OVERHEAD_DISTANCE;
        }
        return Math.max(MIN_DISTANCE, Math.min(MAX_DISTANCE, distance));
    }

    /** Clamps a ceiling-aware camera height, allowing lower heights down to {@link #MIN_CAVERN_HEIGHT} inside caverns. */
    public static float clampCeilingAwareHeight(float height) {
        if (Float.isNaN(height)) {
            return OVERHEAD_DISTANCE;
        }
        return Math.max(MIN_CAVERN_HEIGHT, Math.min(MAX_DISTANCE, height));
    }

    /**
     * Pure ceiling-clamp calculation: scans upward from {@code anchorY + 2} up to {@code anchorY + maxCameraHeight}.
     * If a solid block is encountered at {@code ceilingY}, clamps the camera height to
     * {@code Math.max(MIN_CAVERN_HEIGHT, ceilingY - anchorY - ceilingClearance)} so the camera
     * stays inside the cavern/hall and never clips through ceilings or walls.
     */
    public static float computeCeilingClampedHeight(
            int anchorY,
            int maxCameraHeight,
            int ceilingClearance,
            IntPredicate isSolidAtY
    ) {
        float desired = clampCeilingAwareHeight(maxCameraHeight);
        if (isSolidAtY == null) {
            return desired;
        }
        int clearance = Math.max(1, ceilingClearance);
        int maxScanY = anchorY + Math.max(2, Math.round(desired));
        for (int y = anchorY + 2; y <= maxScanY; y++) {
            if (isSolidAtY.test(y)) {
                int clamped = y - anchorY - clearance;
                return Math.max(MIN_CAVERN_HEIGHT, Math.min(desired, (float) clamped));
            }
        }
        return desired;
    }

    /**
     * Resolves the ceiling-clamped overhead camera height for an anchor in a live Hytale {@link World}.
     */
    public static float resolveCameraHeight(
            World world,
            int anchorX,
            int anchorY,
            int anchorZ,
            int maxCameraHeight,
            int ceilingClearance
    ) {
        if (world == null) {
            return clampCeilingAwareHeight(maxCameraHeight);
        }
        return computeCeilingClampedHeight(
                anchorY,
                maxCameraHeight,
                ceilingClearance,
                y -> isSolidBlock(world, anchorX, y, anchorZ)
        );
    }

    /**
     * Checks whether the block at {@code (bx, by, bz)} in the given world is non-empty (solid/occupying).
     * Returns {@code false} if the chunk section is not loaded or out of vertical bounds.
     */
    public static boolean isSolidBlock(World world, int bx, int by, int bz) {
        if (world == null || by < 0 || by >= 320) {
            return false;
        }
        try {
            ChunkStore chunkStore = world.getChunkStore();
            if (chunkStore == null) {
                return false;
            }
            Ref<ChunkStore> sectionRef = chunkStore.getChunkSectionReferenceAtBlock(bx, by, bz);
            if (sectionRef == null || !sectionRef.isValid()) {
                return false;
            }
            BlockSection blockSection = chunkStore.getStore().getComponent(sectionRef, BlockSection.getComponentType());
            if (blockSection == null) {
                return false;
            }
            int blockId = blockSection.get(
                    bx & ChunkUtil.SIZE_MASK,
                    by & ChunkUtil.SIZE_MASK,
                    bz & ChunkUtil.SIZE_MASK
            );
            return blockId != BlockType.EMPTY_ID;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    /** Overhead camera settings centered directly on the player. */
    public static ServerCameraSettings overheadSettings(float distance) {
        return overheadSettings(distance, 0.0, 0.0, 0.0);
    }

    /**
     * Overhead camera settings with a world-space offset from the player so the view
     * smoothly tracks the placement anchor as the player moves it N/S/E/W.
     */
    public static ServerCameraSettings overheadSettings(
            float distance,
            double offsetX,
            double offsetY,
            double offsetZ
    ) {
        return buildOverheadSettings(clampDistance(distance), offsetX, offsetY, offsetZ);
    }

    /**
     * Ceiling-aware overhead camera settings that allow lower distances (down to {@link #MIN_CAVERN_HEIGHT})
     * inside underground halls/caverns.
     */
    public static ServerCameraSettings ceilingAwareOverheadSettings(
            float height,
            double offsetX,
            double offsetY,
            double offsetZ
    ) {
        return buildOverheadSettings(clampCeilingAwareHeight(height), offsetX, offsetY, offsetZ);
    }

    private static ServerCameraSettings buildOverheadSettings(
            float clampedDistance,
            double offsetX,
            double offsetY,
            double offsetZ
    ) {
        ServerCameraSettings settings = new ServerCameraSettings();
        settings.positionLerpSpeed = 0.14f;
        settings.rotationLerpSpeed = 0.14f;
        settings.distance = clampedDistance;
        settings.displayCursor = true;
        settings.displayReticle = false;
        settings.sendMouseMotion = false;
        settings.mouseInputTargetType = MouseInputTargetType.Block;
        settings.isFirstPerson = false;
        settings.allowPitchControls = false;
        settings.movementForceRotationType = MovementForceRotationType.Custom;
        settings.eyeOffset = true;
        settings.positionDistanceOffsetType = PositionDistanceOffsetType.DistanceOffset;
        settings.positionOffset = new Position(offsetX, offsetY, offsetZ);
        settings.rotationType = RotationType.Custom;
        settings.rotation = new Direction(0.0f, DOWNWARD_PITCH, 0.0f);
        settings.mouseInputType = MouseInputType.LookAtPlane;
        settings.planeNormal = new Vector3f(0.0f, 1.0f, 0.0f);
        return settings;
    }

    /** Packet that locks the client into the overhead camera centered at the given offset. */
    public static SetServerCamera overheadPacket(float distance, double offsetX, double offsetY, double offsetZ) {
        return new SetServerCamera(ClientCameraView.Custom, true, overheadSettings(distance, offsetX, offsetY, offsetZ));
    }

    /** Packet that locks the client into the overhead camera centered on the player. */
    public static SetServerCamera overheadPacket(float distance) {
        return overheadPacket(distance, 0.0, 0.0, 0.0);
    }

    /** Packet that locks the client into a ceiling-clamped overhead camera centered at the given offset. */
    public static SetServerCamera ceilingAwareOverheadPacket(float height, double offsetX, double offsetY, double offsetZ) {
        return new SetServerCamera(
                ClientCameraView.Custom,
                true,
                ceilingAwareOverheadSettings(height, offsetX, offsetY, offsetZ)
        );
    }


    /**
     * Detached overhead camera at a world position. Not attached to the player body,
     * third-person so the body stays visible below, held item hidden.
     */
    public static SetServerCamera freeCameraPacket(double x, double y, double z) {
        ServerCameraSettings settings = new ServerCameraSettings();
        settings.positionLerpSpeed = 0.18f;
        settings.rotationLerpSpeed = 0.18f;
        settings.displayCursor = true;
        settings.displayReticle = false;
        settings.isFirstPerson = false;
        settings.hideHeldItem = true;
        settings.skipCharacterPhysics = false;
        settings.attachedToType = com.hypixel.hytale.protocol.AttachedToType.None;
        settings.positionType = com.hypixel.hytale.protocol.PositionType.Custom;
        settings.position = new Position(x, y, z);
        settings.rotationType = RotationType.Custom;
        settings.rotation = new Direction(0.0f, DOWNWARD_PITCH, 0.0f);
        settings.allowPitchControls = false;
        settings.canMoveType = com.hypixel.hytale.protocol.CanMoveType.AttachedToLocalPlayer;
        return new SetServerCamera(ClientCameraView.Custom, true, settings);
    }

    /** Packet that unlocks the server camera, returning the client to its normal first/third-person view. */
    public static SetServerCamera releasePacket() {
        return new SetServerCamera(ClientCameraView.Custom, false, null);
    }

    /** Centers the overhead camera over the target anchor using the default overhead distance. */
    public static void focusOnAnchor(
            PlayerRef playerRef,
            double playerX,
            double playerY,
            double playerZ,
            int anchorX,
            int anchorY,
            int anchorZ
    ) {
        focusOnAnchor(playerRef, playerX, playerY, playerZ, anchorX, anchorY, anchorZ, OVERHEAD_DISTANCE);
    }

    /** Centers the overhead camera over the target anchor at the resolved (ceiling-clamped) camera height. */
    public static void focusOnAnchor(
            PlayerRef playerRef,
            double playerX,
            double playerY,
            double playerZ,
            int anchorX,
            int anchorY,
            int anchorZ,
            float cameraHeight
    ) {
        if (playerRef == null || playerRef.getPacketHandler() == null) {
            return;
        }
        playerRef.getPacketHandler().writeNoCache(freeCameraPacket(
                anchorX + 0.5,
                anchorY + cameraHeight,
                anchorZ + 0.5
        ));
    }

    /**
     * Releases the server camera lock and clears any server-side camera state when store/ref are available.
     */
    public static void restoreNormal(PlayerRef playerRef, Ref<EntityStore> ref, Store<EntityStore> store) {
        if (store != null && ref != null && ref.isValid()) {
            CameraManager manager = store.getComponent(ref, CameraManager.getComponentType());
            if (manager != null) {
                manager.resetCamera(playerRef);
                return;
            }
        }
        if (playerRef != null && playerRef.getPacketHandler() != null) {
            playerRef.getPacketHandler().writeNoCache(releasePacket());
        }
    }
}
