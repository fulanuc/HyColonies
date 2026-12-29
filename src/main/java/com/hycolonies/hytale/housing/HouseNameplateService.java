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
import org.joml.Vector3d;
import org.joml.Vector3i;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Interacting with a house sign shows the residents in chat. */
public final class HouseNameplateService extends EntityEventSystem<EntityStore, UseBlockEvent.Pre> {

    private final ColonyWorldRegistry registry;
    private static final Map<String, Long> LAST_SHOWN = new ConcurrentHashMap<>();
    private static final long COOLDOWN_MS = 8000L;
    private static final double NEAR = 2.6;

    public HouseNameplateService(ColonyWorldRegistry registry) {
        super(UseBlockEvent.Pre.class);
        this.registry = registry;
    }

    /**
     * Furniture_Village_Sign uses Block_Primary/Block_Secondary, so UseBlockEvent.Pre never fires.
     * Show the residents when the player stands next to the sign, with a cooldown.
     */
    public static void nearby(ColonyWorldRegistry registry, PlayerRef playerRef, Vector3d pos) {
        if (playerRef == null || pos == null || registry == null) {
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
                double dx = (spot.x() + 0.5) - pos.x;
                double dz = (spot.z() + 0.5) - pos.z;
                if (dx * dx + dz * dz > NEAR * NEAR || Math.abs(spot.y() - pos.y) > 3.0) {
                    continue;
                }
                String key = playerRef.getUuid() + "|" + b.getId();
                long now = System.currentTimeMillis();
                Long last = LAST_SHOWN.get(key);
                if (last != null && now - last < COOLDOWN_MS) {
                    return;
                }
                LAST_SHOWN.put(key, now);
                playerRef.sendMessage(Message.raw("[HyColonies] " + HouseNameplateSpot.text(site, b)));
                return;
            }
        }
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
