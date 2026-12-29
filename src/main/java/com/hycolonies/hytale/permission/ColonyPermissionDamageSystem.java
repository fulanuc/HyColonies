package com.hycolonies.hytale.permission;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.permission.ColonyAction;
import com.hycolonies.core.permission.PermissionService;
import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.SystemGroup;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.Damage;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageEventSystem;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageModule;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

/**
 * Enforces ATTACK_COLONISTS: a player whose rank lacks it cannot damage the colony's colonists.
 * Runs in the inspect-damage group so the hit can still be cancelled.
 */
public final class ColonyPermissionDamageSystem extends DamageEventSystem {

    private final ColonyWorldRegistry registry;

    public ColonyPermissionDamageSystem(ColonyWorldRegistry registry) {
        this.registry = registry;
    }

    @Override
    public SystemGroup<EntityStore> getGroup() {
        return DamageModule.get().getInspectDamageGroup();
    }

    @Override
    public Query<EntityStore> getQuery() {
        return Query.any();
    }

    @Override
    public void handle(int index, ArchetypeChunk<EntityStore> chunk, Store<EntityStore> store,
                       CommandBuffer<EntityStore> commandBuffer, Damage damage) {
        if (registry == null || damage == null || damage.isCancelled() || !PermissionService.isEnabled()) {
            return;
        }
        if (!(damage.getSource() instanceof Damage.EntitySource source)) {
            return;
        }
        Ref<EntityStore> attackerRef = source.getRef();
        if (attackerRef == null || !attackerRef.isValid()) {
            return;
        }
        PlayerRef attacker = store.getComponent(attackerRef, PlayerRef.getComponentType());
        if (attacker == null) {
            return;
        }
        UUIDComponent victimUuid = chunk.getComponent(index, UUIDComponent.getComponentType());
        if (victimUuid == null || victimUuid.getUuid() == null) {
            return;
        }
        String uuid = victimUuid.getUuid().toString();
        for (ColonySite site : registry.getSites()) {
            if (!PermissionService.isEnforced(site)) {
                continue;
            }
            boolean colonist = site.getSpawnedNpcUuids().contains(uuid)
                    || site.findColonistByNpcUuid(uuid).isPresent();
            if (!colonist) {
                continue;
            }
            PermissionService.Decision d = PermissionService.check(site,
                    PermissionService.Actor.player(attacker.getUuid(), attacker.getUsername()),
                    ColonyAction.ATTACK_COLONISTS);
            if (!d.allowed()) {
                damage.setCancelled(true);
                ColonyPermissionLookup.warn(attacker, d.reason());
            }
            return;
        }
    }
}
