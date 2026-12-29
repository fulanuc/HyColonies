package com.hycolonies.hytale.flag;

import com.hycolonies.core.flag.LegacyBannerStates;
import com.hypixel.hytale.assetstore.map.BlockTypeAssetMap;
import com.hypixel.hytale.component.Holder;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.events.ChunkSectionPreLoadProcessEvent;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;

/**
 * On chunk section load, replaces banner blocks saved by the earlier per-combination build with the
 * lean colour state of the same primary colour. Unknown blocks keep their saved id, so the legacy id
 * is still readable here.
 */
public final class LegacyBannerMigration {

    private static final java.util.concurrent.atomic.AtomicInteger migrated = new java.util.concurrent.atomic.AtomicInteger();

    private LegacyBannerMigration() {
    }

    public static int migratedCount() {
        return migrated.get();
    }

    public static void onSectionPreLoad(ChunkSectionPreLoadProcessEvent event) {
        try {
            Holder<ChunkStore> holder = event.getHolder();
            if (holder == null) {
                return;
            }
            BlockSection section = holder.getComponent(BlockSection.getComponentType());
            if (section == null) {
                return;
            }
            BlockTypeAssetMap<String, BlockType> map = BlockType.getAssetMap();
            if (map == null) {
                return;
            }
            var palette = section.getChunkSection();
            if (palette == null) {
                return;
            }
            java.util.Map<Integer, Integer> replace = new java.util.HashMap<>();
            palette.values().forEach(id -> {
                BlockType bt = map.getAsset(id);
                if (bt == null || bt.getId() == null || !bt.getId().startsWith(LegacyBannerStates.STATE_PREFIX)) {
                    return;
                }
                String target = LegacyBannerStates.remap(bt.getId());
                if (target == null) {
                    return;
                }
                int idx = map.getIndex(target);
                if (idx > 0) {
                    replace.put(id, idx);
                }
            });
            if (replace.isEmpty()) {
                return;
            }
            int changed = 0;
            for (int y = 0; y < 32; y++) {
                for (int z = 0; z < 32; z++) {
                    for (int x = 0; x < 32; x++) {
                        Integer to = replace.get(section.get(x, y, z));
                        if (to != null && section.set(x, y, z, to)) {
                            changed++;
                        }
                    }
                }
            }
            if (changed > 0) {
                int total = migrated.addAndGet(changed);
                System.out.println("[HyColonies] Migrated " + changed + " legacy combination banner block(s) to colour states (total " + total + ").");
            }
        } catch (RuntimeException e) {
            // never block chunk loading
        }
    }
}
