package com.hycolonies.hytale;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.SystemGroup;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.server.core.modules.entity.damage.Damage;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageEventSystem;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageModule;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

/**
 * Hytale ECS damage listener that combat-tags players when they take or deal damage,
 * and immediately cancels any active bird's-eye placement session if the player takes damage.
 */
public final class BirdEyeCombatDamageSystem extends DamageEventSystem {

    private final BirdEyePlacementController placementController;

    public BirdEyeCombatDamageSystem(BirdEyePlacementController placementController) {
        this.placementController = placementController;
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
    public void handle(
            int index,
            ArchetypeChunk<EntityStore> chunk,
            Store<EntityStore> store,
            CommandBuffer<EntityStore> commandBuffer,
            Damage damage
    ) {
        if (placementController == null || damage == null || damage.isCancelled() || damage.getAmount() <= 0.0f) {
            return;
        }

        // 1. Victim took damage -> record combat and immediately abort active bird's-eye placement
        PlayerRef victim = chunk.getComponent(index, PlayerRef.getComponentType());
        if (victim != null) {
            placementController.getCombatGuard().recordCombat(victim.getUuid());
            if (placementController.getSessions().isPlacing(victim.getUuid())) {
                Ref<EntityStore> victimRef = chunk.getReferenceTo(index);
                placementController.cancelOnDamage(victim, victimRef, store);
            }
        }

        // 2. Attacker dealt damage -> record combat tag for the attacking player
        if (damage.getSource() instanceof Damage.EntitySource entitySource) {
            Ref<EntityStore> attackerRef = entitySource.getRef();
            if (attackerRef != null && attackerRef.isValid()) {
                PlayerRef attacker = store.getComponent(attackerRef, PlayerRef.getComponentType());
                if (attacker != null) {
                    placementController.getCombatGuard().recordCombat(attacker.getUuid());
                }
            }
        }
    }
}
