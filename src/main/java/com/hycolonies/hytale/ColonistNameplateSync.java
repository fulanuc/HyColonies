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
        String base = colonist.formatNameplate();
        ColonyLookup lookup = colonyLookup;
        if (lookup != null) {
            try {
                ColonySite site = lookup.colonyOf(colonist);
                if (site != null) {
                    var flag = com.hycolonies.core.flag.FlagService.flagOf(site);
                    return "[" + flag.getColor().getDisplayName() + "] " + base;
                }
            } catch (RuntimeException ignored) {
                // fall through
            }
        }
        return base;
    }

    /** Colony whose flag colours the nameplate of this colonist (set by ColonyIdentitySync). */
    public interface ColonyLookup {
        ColonySite colonyOf(ColonistRecord colonist);
    }

    private static volatile ColonyLookup colonyLookup;

    public static void setColonyLookup(ColonyLookup lookup) {
        colonyLookup = lookup;
    }

    /** Prefixes the nameplate with the colony emblem mark and colours it with the colony colour. */
    static boolean applyColonyColor(Nameplate plate, ColonistRecord colonist) {
        ColonyLookup lookup = colonyLookup;
        if (lookup == null || plate == null) {
            return false;
        }
        try {
            ColonySite site = lookup.colonyOf(colonist);
            if (site == null) {
                return false;
            }
            com.hycolonies.core.flag.ColonyColor color = com.hycolonies.core.flag.FlagService.flagOf(site).getColor();
            // Dark colony colours (luminance < 60, e.g. black) are lightened so the name stays readable.
            int rgb = com.hycolonies.core.flag.FlagAssets.readableTextRgb(color);
            int wantR = (rgb >> 16) & 0xFF, wantG = (rgb >> 8) & 0xFF, wantB = rgb & 0xFF;
            com.hypixel.hytale.protocol.Color cur = plate.getColor();
            if (cur != null && (cur.red & 0xFF) == wantR && (cur.green & 0xFF) == wantG
                    && (cur.blue & 0xFF) == wantB) {
                return false;
            }
            plate.setColor(new com.hypixel.hytale.protocol.Color(
                    (byte) wantR, (byte) wantG, (byte) wantB));
            return true;
        } catch (RuntimeException ignored) {
            // colour is cosmetic
            return false;
        }
    }

    public static String colonyPrefix(ColonySite site) {
        if (site == null) {
            return "";
        }
        return com.hycolonies.core.flag.FlagService.flagOf(site).getPattern().getDisplayName();
    }

    public static boolean applyNameplate(Store<EntityStore> store, Ref<EntityStore> entityRef, ColonistRecord colonist) {
        if (store == null || entityRef == null || !entityRef.isValid() || colonist == null) {
            return false;
        }
        String text = formatLabel(colonist);
        try {
            Nameplate existing = store.getComponent(entityRef, Nameplate.getComponentType());
            if (existing != null) {
                boolean changed = false;
                if (!text.equals(existing.getText())) {
                    existing.setText(text);
                    changed = true;
                }
                return applyColonyColor(existing, colonist) || changed;
            }
            Nameplate created = new Nameplate(text);
            applyColonyColor(created, colonist);
            store.putComponent(entityRef, Nameplate.getComponentType(), created);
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
