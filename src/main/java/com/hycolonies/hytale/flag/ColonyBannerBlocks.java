package com.hycolonies.hytale.flag;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.flag.ColonyFlag;
import com.hycolonies.core.flag.FlagAssets;
import com.hycolonies.core.flag.FlagService;
import com.hypixel.hytale.assetstore.map.BlockTypeAssetMap;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;

/**
 * Resolves the colony banner block (custom pre-tinted {@code HyColonies_Colony_Banner}, one block
 * state per pattern/primary/secondary) for a colony, with the vanilla hanging banner as fallback.
 */
public final class ColonyBannerBlocks {

    public static final String VANILLA_BANNER = "Furniture_Human_Ruins_Banner";

    private static volatile ColonyWorldRegistry registry;

    private ColonyBannerBlocks() {
    }

    public static void setRegistry(ColonyWorldRegistry reg) {
        registry = reg;
    }

    public record Resolved(int index, BlockType blockType, String id, boolean custom) {
    }

    public static int indexOf(String id) {
        try {
            BlockTypeAssetMap<String, BlockType> map = BlockType.getAssetMap();
            if (map == null || id == null) {
                return -1;
            }
            return map.getIndex(id);
        } catch (RuntimeException e) {
            return -1;
        }
    }

    public static boolean customBannerAvailable() {
        return indexOf(FlagAssets.BANNER_BLOCK_ID) > 0;
    }

    /** Colony whose centre is closest to (x, z), or null. */
    public static ColonySite nearestColony(int x, int z) {
        ColonyWorldRegistry reg = registry;
        if (reg == null) {
            return null;
        }
        ColonySite best = null;
        double bestD = Double.MAX_VALUE;
        for (ColonySite s : reg.getSites()) {
            if (s == null) {
                continue;
            }
            double d = s.distanceTo(x + 0.5, z + 0.5);
            if (d < bestD) {
                bestD = d;
                best = s;
            }
        }
        return best;
    }

    /**
     * Banner block for the colony nearest to (x, z): the pre-tinted state of the custom banner,
     * else the custom banner default state, else the vanilla banner. Null if none exists.
     */
    public static Resolved resolveFor(int x, int z) {
        ColonySite site = nearestColony(x, z);
        ColonyFlag flag = site == null ? null : FlagService.flagOf(site);
        return resolve(flag);
    }

    public static Resolved resolve(ColonyFlag flag) {
        BlockTypeAssetMap<String, BlockType> map;
        try {
            map = BlockType.getAssetMap();
        } catch (RuntimeException e) {
            return null;
        }
        if (map == null) {
            return null;
        }
        if (flag != null) {
            String stateId = FlagAssets.bannerStateBlockId(flag);
            int idx = indexOf(stateId);
            if (idx > 0) {
                return new Resolved(idx, map.getAsset(idx), stateId, true);
            }
        }
        int base = indexOf(FlagAssets.BANNER_BLOCK_ID);
        if (base > 0) {
            return new Resolved(base, map.getAsset(base), FlagAssets.BANNER_BLOCK_ID, true);
        }
        int vanilla = indexOf(VANILLA_BANNER);
        if (vanilla > 0) {
            return new Resolved(vanilla, map.getAsset(vanilla), VANILLA_BANNER, false);
        }
        return null;
    }

    /** True if the id is any colony banner block (custom base, custom state or vanilla fallback). */
    public static boolean isBannerId(String id) {
        if (id == null) {
            return false;
        }
        return id.equals(FlagAssets.BANNER_BLOCK_ID)
                || id.startsWith("*" + FlagAssets.BANNER_BLOCK_ID + "_")
                || id.equals(VANILLA_BANNER)
                || id.equals("Furniture_Outlander_Banner");
    }
}
