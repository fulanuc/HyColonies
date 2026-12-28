package com.hycolonies.hytale;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.entity.nameplate.Nameplate;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import java.util.UUID;

/**
 * Synchronizes Hytale 0.8.3 {@link Nameplate} components above live colonist NPCs
 * in the format {@code Nome • Funcao • Nv X}.
 */
public final class ColonistNameplateSync {

    private ColonistNameplateSync() {
    }

    public static String formatLabel(ColonistRecord colonist) {
        if (colonist == null) {
            return "";
        }
        return colonist.formatNameplate();
    }

    public static boolean applyNameplate(Store<EntityStore> store, Ref<EntityStore> entityRef, ColonistRecord colonist) {
        if (store == null || entityRef == null || !entityRef.isValid() || colonist == null) {
            return false;
        }
        String text = formatLabel(colonist);
        try {
            Nameplate existing = store.getComponent(entityRef, Nameplate.getComponentType());
            if (existing != null) {
                if (!text.equals(existing.getText())) {
                    existing.setText(text);
                    return true;
                }
                return false;
            }
            store.putComponent(entityRef, Nameplate.getComponentType(), new Nameplate(text));
            return true;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    /**
     * Refreshes nameplates for all currently live colonist NPCs in a single {@link ColonySite}.
     */
    public static void syncColonyNameplates(World world, ColonySite site) {
        if (world == null || site == null) {
            return;
        }
        Runnable task = () -> {
            EntityStore entityStore = world.getEntityStore();
            if (entityStore == null) {
                return;
            }
            Store<EntityStore> store = entityStore.getStore();
            for (ColonistRecord colonist : site.getColonists()) {
                String rawUuid = colonist.getNpcUuid();
                if (rawUuid == null || rawUuid.isBlank()) {
                    continue;
                }
                try {
                    Ref<EntityStore> ref = entityStore.getRefFromUUID(UUID.fromString(rawUuid));
                    if (ref != null && ref.isValid()) {
                        applyNameplate(store, ref, colonist);
                    }
                } catch (IllegalArgumentException ignored) {
                    // ignore malformed uuid
                }
            }
        };
        if (world.isInThread()) {
            task.run();
        } else {
            world.execute(task);
        }
    }

    /**
     * Refreshes nameplates for all live colonist NPCs across all sites in {@code registry}.
     */
    public static void syncAllWorldNameplates(World world, ColonyWorldRegistry registry) {
        if (world == null || registry == null) {
            return;
        }
        for (ColonySite site : registry.getSites()) {
            if (!site.getColonists().isEmpty()) {
                syncColonyNameplates(world, site);
            }
        }
    }
}
