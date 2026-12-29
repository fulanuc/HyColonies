package com.hycolonies.hytale.housing;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.housing.HouseNameplateSpot;
import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.event.events.ecs.UseBlockEvent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3i;

/** Interacting with a house sign shows the residents in chat. */
public final class HouseNameplateService extends EntityEventSystem<EntityStore, UseBlockEvent.Pre> {

    private final ColonyWorldRegistry registry;

    public HouseNameplateService(ColonyWorldRegistry registry) {
        super(UseBlockEvent.Pre.class);
        this.registry = registry;
    }

    @Override
    public Query<EntityStore> getQuery() {
        return Query.any();
    }

    @Override
    public void handle(int index, ArchetypeChunk<EntityStore> chunk, Store<EntityStore> store,
                       CommandBuffer<EntityStore> commandBuffer, UseBlockEvent.Pre event) {
        if (event == null || registry == null) {
            return;
        }
        Vector3i pos = event.getTargetBlock();
        PlayerRef playerRef = chunk.getComponent(index, PlayerRef.getComponentType());
        if (pos == null || playerRef == null) {
            return;
        }
        for (ColonySite site : registry.getSites()) {
            for (ColonyBuilding b : site.getBuildings()) {
                if (b == null || b.getType() == null || !b.getType().isResidential() || b.getLevel() <= 0) {
                    continue;
                }
                HouseNameplateSpot.Spot spot = HouseNameplateSpot.spot(b);
                if (spot == null) {
                    continue;
                }
                if (spot.x() == pos.x && spot.z() == pos.z && Math.abs(spot.y() - pos.y) <= 1) {
                    playerRef.sendMessage(Message.raw("[HyColonies] " + HouseNameplateSpot.text(site, b)));
                    return;
                }
            }
        }
    }
}
