package com.hycolonies.hytale.flag;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.FootprintBox;
import com.hycolonies.core.flag.ColonyColor;
import com.hycolonies.core.flag.ColonyFlag;
import com.hycolonies.core.flag.FlagService;
import com.hypixel.hytale.assetstore.map.BlockTypeAssetMap;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.chunk.BlockOperations;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Places the colony banner at the Town Hall and at guard posts / other finished buildings, and keeps
 * the coloured cloth in the colony colour.
 *
 * <p>Vanilla 0.8.3 has no dyeable banner: {@code Furniture_Human_Ruins_Banner} is the closest banner
 * block, so each colony banner is that banner standing on a pole with one
 * {@code Cloth_Block_Wool_<colour>} block (the colony colour) beside it. When the banner block is
 * missing, a 3-block wool stack in the colony colour is used instead.
 */
public final class ColonyBannerService {

    public static final String BANNER_BLOCK_ID = "Furniture_Human_Ruins_Banner";
    public static final String POLE_BLOCK_ID = "Wood_Softwood_Fence";

    private final ColonyWorldRegistry registry;
    private final Set<String> warned = new HashSet<>();

    public ColonyBannerService(ColonyWorldRegistry registry) {
        this.registry = registry;
    }

    public record BannerSpot(String buildingId, int x, int y, int z) {
    }

    /** Banner spots: Town Hall first, then every other finished building (guard posts included later). */
    public static List<BannerSpot> spotsFor(ColonySite site) {
        List<BannerSpot> out = new ArrayList<>();
        site.ensureBuildingsInitialized();
        boolean activeSite = site.getStage() != null && site.getStage().isActiveSettlement();
        var townHall = site.findTownHall();
        if (townHall.isPresent()) {
            ColonyBuilding th = townHall.get();
            if (th.getLevel() > 0 || activeSite) {
                out.add(spot(th));
            }
        } else if (activeSite) {
            out.add(new BannerSpot("town_hall", site.getX(), site.getY(), site.getZ() + 6));
        }
        for (ColonyBuilding b : site.getBuildings()) {
            if (b == null || b.getType() == null || b.getType() == com.hycolonies.core.building.BuildingType.TOWN_HALL) {
                continue;
            }
            if (b.getLevel() > 0) {
                out.add(spot(b));
            }
        }
        return out;
    }

    private static BannerSpot spot(ColonyBuilding b) {
        // Blueprint BANNER if present; otherwise beside the door axis, outside the front face.
        int[] p = com.hycolonies.core.flag.ColonyBannerSpot.spot(b);
        return new BannerSpot(b.getId(), p[0], p[1], p[2]);
    }

    /** Updates banners for every colony. Must run on the world thread. Returns blocks changed. */
    public int updateAll(World world) {
        int changed = 0;
        for (ColonySite site : registry.getSites()) {
            try {
                changed += update(world, site);
            } catch (RuntimeException ignored) {
                // keep going with other colonies
            }
        }
        return changed;
    }

    public int update(World world, ColonySite site) {
        if (world == null || site == null) {
            return 0;
        }
        ColonyFlag flag = FlagService.flagOf(site);
        String cloth = flag.getColor().getWoolBlockId();
        ColonyBannerBlocks.Resolved custom = ColonyBannerBlocks.customBannerAvailable()
                ? ColonyBannerBlocks.resolve(flag) : null;
        int changed = 0;
        for (BannerSpot s : spotsFor(site)) {
            if (custom != null && custom.custom()) {
                changed += placeCustomBanner(world, s, custom);
            } else {
                changed += placeBanner(world, s, cloth);
            }
        }
        return changed;
    }

    /**
     * Custom colony banner: the pre-tinted {@code HyColonies_Colony_Banner} state for this colony's
     * flag. The model stands on the ground and includes its own pole. The old wool colour block beside it is removed (turned to air) when it
     * is one of our wool colours, since the banner itself now shows the emblem and colours.
     */
    private int placeCustomBanner(World world, BannerSpot s, ColonyBannerBlocks.Resolved banner) {
        int ground = surfaceY(world, s.x(), s.z(), s.y() - 1);
        if (ground == Integer.MIN_VALUE) {
            return 0;
        }
        int base = ground + 1;
        int changed = 0;
        // banner_v1 ColonyBanner is a standing 1x2 model with its own Pole, Base and Finial,
        // so it is placed on the ground block. The old fence pole and the banner that used to
        // hang one block above it are cleared when they are ours.
        Set<String> replaceable = new HashSet<>();
        replaceable.add(BANNER_BLOCK_ID);
        replaceable.add(ColonyBannerBlocks.VANILLA_BANNER);
        replaceable.add(POLE_BLOCK_ID);
        String current = blockIdAt(world, s.x(), base, s.z());
        if (current != null && !current.equals(banner.id())
                && (com.hycolonies.core.movement.ColonistGroundResolver.isPassableBlock(current)
                    || replaceable.contains(current) || ColonyBannerBlocks.isBannerId(current))) {
            changed += setRaw(world, s.x(), base, s.z(), banner.index(), banner.blockType(), bannerRotation());
        }
        String above = blockIdAt(world, s.x(), base + 1, s.z());
        if (above != null && (above.equals(BANNER_BLOCK_ID) || above.equals(ColonyBannerBlocks.VANILLA_BANNER)
                || ColonyBannerBlocks.isBannerId(above))) {
            changed += setRaw(world, s.x(), base + 1, s.z(), BlockType.EMPTY_ID, BlockType.EMPTY, 0);
        }
        for (int dy = 0; dy <= 1; dy++) {
            String side = blockIdAt(world, s.x() + 1, base + dy, s.z());
            if (side != null && woolIds().contains(side)) {
                changed += setRaw(world, s.x() + 1, base + dy, s.z(), BlockType.EMPTY_ID, BlockType.EMPTY, 0);
            }
        }
        return changed;
    }

    /** The automatic banner stands on the south side of the building, so its cloth faces south (default). */
    private static int bannerRotation() {
        return 0;
    }

    private int setRaw(World world, int x, int y, int z, int idx, BlockType bt, int rotation) {
        if (idx < 0 || bt == null) {
            return 0;
        }
        ChunkStore chunkStore = world.getChunkStore();
        Ref<ChunkStore> sectionRef = chunkStore.getChunkSectionReferenceAtBlock(x, y, z);
        if (sectionRef == null || !sectionRef.isValid()) {
            return 0;
        }
        boolean ok = BlockOperations.setBlock(chunkStore, sectionRef, x, y, z, idx, bt, rotation, 0, 0);
        return ok ? 1 : 0;
    }

    private int placeBanner(World world, BannerSpot s, String cloth) {
        int ground = surfaceY(world, s.x(), s.z(), s.y() - 1);
        if (ground == Integer.MIN_VALUE) {
            return 0; // chunk not loaded
        }
        int base = ground + 1;
        int changed = 0;
        boolean bannerOk = blockIndex(BANNER_BLOCK_ID) > 0;
        if (bannerOk) {
            changed += setIfDifferent(world, s.x(), base, s.z(), POLE_BLOCK_ID, Set.of(POLE_BLOCK_ID));
            changed += setIfDifferent(world, s.x(), base + 1, s.z(), BANNER_BLOCK_ID, Set.of(BANNER_BLOCK_ID));
            changed += setIfDifferent(world, s.x() + 1, base + 1, s.z(), cloth, woolIds());
        } else {
            for (int dy = 0; dy < 3; dy++) {
                changed += setIfDifferent(world, s.x(), base + dy, s.z(), cloth, woolIds());
            }
        }
        return changed;
    }

    private static Set<String> woolIds() {
        Set<String> ids = new HashSet<>();
        for (ColonyColor c : ColonyColor.values()) {
            ids.add(c.getWoolBlockId());
        }
        return ids;
    }

    /** Replaces the block only when it is air or one of the replaceable ids (our own previous banner parts). */
    private int setIfDifferent(World world, int x, int y, int z, String targetId, Set<String> replaceable) {
        String current = blockIdAt(world, x, y, z);
        if (current == null) {
            return 0;
        }
        if (current.equals(targetId)) {
            return 0;
        }
        boolean air = com.hycolonies.core.movement.ColonistGroundResolver.isPassableBlock(current);
        if (!air && !replaceable.contains(current)) {
            return 0;
        }
        int idx = blockIndex(targetId);
        if (idx <= 0) {
            if (warned.add(targetId)) {
                System.out.println("[HyColonies] Banner block not found: " + targetId);
            }
            return 0;
        }
        ChunkStore chunkStore = world.getChunkStore();
        Ref<ChunkStore> sectionRef = chunkStore.getChunkSectionReferenceAtBlock(x, y, z);
        if (sectionRef == null || !sectionRef.isValid()) {
            return 0;
        }
        BlockType bt = BlockType.getAssetMap().getAsset(idx);
        boolean ok = BlockOperations.setBlock(chunkStore, sectionRef, x, y, z, idx, bt, 0, 0, 0);
        return ok ? 1 : 0;
    }

    private static int blockIndex(String id) {
        try {
            BlockTypeAssetMap<String, BlockType> map = BlockType.getAssetMap();
            if (map == null) {
                return -1;
            }
            int idx = map.getIndex(id);
            return idx;
        } catch (RuntimeException e) {
            return -1;
        }
    }

    private static String blockIdAt(World world, int x, int y, int z) {
        try {
            ChunkStore chunkStore = world.getChunkStore();
            Ref<ChunkStore> sectionRef = chunkStore.getChunkSectionReferenceAtBlock(x, y, z);
            if (sectionRef == null || !sectionRef.isValid()) {
                return null;
            }
            BlockSection sec = chunkStore.getStore().getComponent(sectionRef, BlockSection.getComponentType());
            if (sec == null) {
                return null;
            }
            int id = sec.get(x & ChunkUtil.SIZE_MASK, y & ChunkUtil.SIZE_MASK, z & ChunkUtil.SIZE_MASK);
            if (id <= 0 || id == BlockType.EMPTY_ID) {
                return "Empty";
            }
            BlockType bt = BlockType.getAssetMap().getAsset(id);
            return bt != null && bt.getId() != null ? bt.getId() : "Empty";
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Highest non-air block at (x, z), scanning down from a little above the building base. */
    private static int surfaceY(World world, int x, int z, int startY) {
        ChunkStore chunkStore = world.getChunkStore();
        Ref<ChunkStore> any = chunkStore.getChunkSectionReferenceAtBlock(x, startY, z);
        if (any == null || !any.isValid()) {
            return Integer.MIN_VALUE;
        }
        for (int y = startY + 6; y >= startY - 8; y--) {
            String id = blockIdAt(world, x, y, z);
            if (id == null) {
                continue;
            }
            if (!com.hycolonies.core.movement.ColonistGroundResolver.isPassableBlock(id)
                    && !com.hycolonies.core.movement.ColonistGroundResolver.isRoofOrOverheadBlock(id)) {
                return y;
            }
        }
        return startY;
    }
}
