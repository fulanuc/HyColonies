package com.hycolonies.hytale;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.request.CourierEngine;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import java.util.UUID;

/**
 * Live Hytale 0.8.3 bridge driving physical Courier NPCs using {@link NativeColonistWalker}
 * (Kweebec-style Leash + Seek pathfinding with {@link com.hycolonies.core.movement.RoadRoutePlanner}).
 */
public class HytaleCourierBridge implements CourierEngine.CourierNpcMotor {

    private final World world;
    private final NativeColonistWalker nativeWalker;

    public HytaleCourierBridge(World world, NativeColonistWalker nativeWalker) {
        this.world = world;
        this.nativeWalker = nativeWalker;
    }

    @Override
    public boolean isCourierNpcLoaded(ColonySite site, ColonistRecord courier) {
        if (world == null || courier == null || courier.getNpcUuid() == null || courier.getNpcUuid().isBlank()) {
            return false;
        }
        try {
            Ref<EntityStore> ref = world.getEntityStore().getRefFromUUID(UUID.fromString(courier.getNpcUuid()));
            return ref != null && ref.isValid();
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }

    @Override
    public boolean moveCourierTo(
            ColonySite site,
            ColonistRecord courier,
            double destX,
            double destY,
            double destZ,
            double reach
    ) {
        if (nativeWalker == null || courier == null || courier.getNpcUuid() == null) {
            return false;
        }
        NativeColonistWalker.WalkStatus status =
                nativeWalker.walkTo(site, courier.getNpcUuid(), destX, destY, destZ, reach);
        return status == NativeColonistWalker.WalkStatus.ARRIVED;
    }
}
