package com.hycolonies.hytale.permission;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.building.WarehouseStorageService;
import com.hycolonies.core.permission.ColonyAction;
import com.hycolonies.core.permission.PermissionService;
import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.event.events.ecs.UseBlockEvent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3i;

import java.util.Locale;

/**
 * Enforces OPEN_CONTAINERS: using a chest/crate/container inside a player-colony area, or any
 * Warehouse chest of that colony, requires the rank's OPEN_CONTAINERS permission.
 */
public final class ColonyPermissionUseBlockSystem extends EntityEventSystem<EntityStore, UseBlockEvent.Pre> {

    private final ColonyWorldRegistry registry;

    public ColonyPermissionUseBlockSystem(ColonyWorldRegistry registry) {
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
        if (event == null || event.isCancelled() || registry == null || !PermissionService.isEnabled()) {
            return;
        }
        Vector3i pos = event.getTargetBlock();
        if (pos == null) {
            return;
        }
        PlayerRef playerRef = chunk.getComponent(index, PlayerRef.getComponentType());
        if (playerRef == null) {
            return;
        }
        ColonySite site = ColonyPermissionLookup.findEnforcedColonyAt(registry, pos.x, pos.z);
        boolean warehouseChest = false;
        if (site == null) {
            for (ColonySite s : registry.getSites()) {
                if (PermissionService.isEnforced(s) && isWarehouseChest(s, pos)) {
                    site = s;
                    warehouseChest = true;
                    break;
                }
            }
        } else {
            warehouseChest = isWarehouseChest(site, pos);
        }
        if (site == null) {
            return;
        }
        if (!warehouseChest && !isContainer(event.getBlockType())) {
            return;
        }
        PermissionService.Decision d = PermissionService.check(site,
                PermissionService.Actor.player(playerRef.getUuid(), playerRef.getUsername()),
                ColonyAction.OPEN_CONTAINERS);
        if (!d.allowed()) {
            event.setCancelled(true);
            ColonyPermissionLookup.warn(playerRef, d.reason());
        }
    }

    static boolean isWarehouseChest(ColonySite site, Vector3i pos) {
        try {
            for (int[] c : WarehouseStorageService.getWarehouseChestWorldCoords(site)) {
                if (c[0] == pos.x && c[1] == pos.y && c[2] == pos.z) {
                    return true;
                }
            }
        } catch (RuntimeException ignored) {
            // Blueprint data unavailable: fall back to container detection.
        }
        return false;
    }

    static boolean isContainer(BlockType type) {
        if (type == null || type.getId() == null) {
            return false;
        }
        String id = type.getId().toLowerCase(Locale.ROOT);
        if (id.contains("armor")) {
            return false;
        }
        return id.contains("chest") || id.contains("crate") || id.contains("barrel")
                || id.contains("container") || id.contains("storage");
    }
}
