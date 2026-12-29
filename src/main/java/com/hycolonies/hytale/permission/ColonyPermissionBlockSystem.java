package com.hycolonies.hytale.permission;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.permission.ColonyAction;
import com.hycolonies.core.permission.PermissionService;
import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EcsEvent;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.server.core.event.events.ecs.BreakBlockEvent;
import com.hypixel.hytale.server.core.event.events.ecs.DamageBlockEvent;
import com.hypixel.hytale.server.core.event.events.ecs.PlaceBlockEvent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3i;

/**
 * Enforces PLACE_BLOCKS / BREAK_BLOCKS ranks inside player-colony areas.
 * Registered once; it listens to {@link PlaceBlockEvent} and registers sibling listeners for
 * {@link BreakBlockEvent} and {@link DamageBlockEvent} through the same store registry is not
 * possible from here, so break/damage are separate nested systems registered by the plugin.
 */
public final class ColonyPermissionBlockSystem extends EntityEventSystem<EntityStore, PlaceBlockEvent> {

    private final ColonyWorldRegistry registry;

    public ColonyPermissionBlockSystem(ColonyWorldRegistry registry) {
        super(PlaceBlockEvent.class);
        this.registry = registry;
    }

    public BreakListener breakListener() {
        return new BreakListener(registry);
    }

    public DamageListener damageListener() {
        return new DamageListener(registry);
    }

    @Override
    public Query<EntityStore> getQuery() {
        return Query.any();
    }

    @Override
    public void handle(int index, ArchetypeChunk<EntityStore> chunk, Store<EntityStore> store,
                       CommandBuffer<EntityStore> commandBuffer, PlaceBlockEvent event) {
        if (event == null || event.isCancelled()) {
            return;
        }
        if (deny(registry, chunk, index, event.getTargetBlock(), ColonyAction.PLACE_BLOCKS)) {
            event.setCancelled(true);
        }
    }

    static boolean deny(ColonyWorldRegistry registry, ArchetypeChunk<EntityStore> chunk, int index,
                        Vector3i pos, ColonyAction action) {
        if (registry == null || pos == null || !PermissionService.isEnabled()) {
            return false;
        }
        PlayerRef playerRef = chunk.getComponent(index, PlayerRef.getComponentType());
        if (playerRef == null) {
            return false;
        }
        ColonySite site = ColonyPermissionLookup.findEnforcedColonyAt(registry, pos.x, pos.z);
        if (site == null) {
            return false;
        }
        PermissionService.Decision d = PermissionService.check(site,
                PermissionService.Actor.player(playerRef.getUuid(), playerRef.getUsername()), action);
        if (!d.allowed()) {
            ColonyPermissionLookup.warn(playerRef, d.reason());
            return true;
        }
        return false;
    }

    public static final class BreakListener extends EntityEventSystem<EntityStore, BreakBlockEvent> {
        private final ColonyWorldRegistry registry;

        BreakListener(ColonyWorldRegistry registry) {
            super(BreakBlockEvent.class);
            this.registry = registry;
        }

        @Override
        public Query<EntityStore> getQuery() {
            return Query.any();
        }

        @Override
        public void handle(int index, ArchetypeChunk<EntityStore> chunk, Store<EntityStore> store,
                           CommandBuffer<EntityStore> commandBuffer, BreakBlockEvent event) {
            if (event == null || event.isCancelled()) {
                return;
            }
            if (deny(registry, chunk, index, event.getTargetBlock(), ColonyAction.BREAK_BLOCKS)) {
                event.setCancelled(true);
            }
        }
    }

    public static final class DamageListener extends EntityEventSystem<EntityStore, DamageBlockEvent> {
        private final ColonyWorldRegistry registry;

        DamageListener(ColonyWorldRegistry registry) {
            super(DamageBlockEvent.class);
            this.registry = registry;
        }

        @Override
        public Query<EntityStore> getQuery() {
            return Query.any();
        }

        @Override
        public void handle(int index, ArchetypeChunk<EntityStore> chunk, Store<EntityStore> store,
                           CommandBuffer<EntityStore> commandBuffer, DamageBlockEvent event) {
            if (event == null || event.isCancelled()) {
                return;
            }
            if (deny(registry, chunk, index, event.getTargetBlock(), ColonyAction.BREAK_BLOCKS)) {
                event.setCancelled(true);
            }
        }
    }
}
