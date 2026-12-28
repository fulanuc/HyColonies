package com.hycolonies.hytale;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyStage;
import com.hypixel.hytale.assetstore.map.BlockTypeAssetMap;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.chunk.BlockOperations;
import com.hypixel.hytale.server.core.universe.world.chunk.heightmap.HeightmapColumn;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Incremental physical settlement builder for Hytale 0.8.x.
 * Generates stage-by-stage blueprints and materializes them safely on the World thread
 * via {@link BlockOperations#setBlock} while tracking {@link ColonySite#getLastBuiltStage()}.
 */
public class SettlementBuilder {

    public enum BlockMaterial {
        AIR,
        STONE_FLOOR,
        STONE_WALL,
        WOOD_PLANK,
        WOOD_LOG,
        ROOF,
        FENCE,
        LANTERN,
        CRATE,
        FARMLAND,
        ORE_BLOCK,
        FORGE,
        BANNER
    }

    public record BlockPlacement(int dx, int dy, int dz, BlockMaterial material) {
    }

    private record ResolvedBlock(int index, BlockType blockType) {
    }

    private static final Map<BlockMaterial, String[]> MATERIAL_CANDIDATES = new EnumMap<>(BlockMaterial.class);

    static {
        MATERIAL_CANDIDATES.put(BlockMaterial.AIR, new String[]{"Empty", "Air"});
        MATERIAL_CANDIDATES.put(BlockMaterial.STONE_FLOOR, new String[]{
                "Rock_Stone_Cobble", "Rock_Stone", "Rock_Basalt_Cobble", "Rock_Marble"
        });
        MATERIAL_CANDIDATES.put(BlockMaterial.STONE_WALL, new String[]{
                "Rock_Stone_Brick", "Rock_Stone_Cobble", "Rock_Stone", "Rock_Sandstone_Brick"
        });
        MATERIAL_CANDIDATES.put(BlockMaterial.WOOD_PLANK, new String[]{
                "Wood_Oak_Planks", "Wood_Birch_Planks", "Wood_Spruce_Planks", "Wood_Planks"
        });
        MATERIAL_CANDIDATES.put(BlockMaterial.WOOD_LOG, new String[]{
                "Wood_Oak_Trunk", "Wood_Birch_Trunk", "Wood_Spruce_Trunk", "Wood_Oak_Log"
        });
        MATERIAL_CANDIDATES.put(BlockMaterial.ROOF, new String[]{
                "Wood_Spruce_Planks", "Wood_Oak_Planks", "Rock_Slate_Brick", "Rock_Stone_Brick"
        });
        MATERIAL_CANDIDATES.put(BlockMaterial.FENCE, new String[]{
                "Wood_Oak_Fence", "Furniture_Crude_Fence", "Wood_Oak_Planks"
        });
        MATERIAL_CANDIDATES.put(BlockMaterial.LANTERN, new String[]{
                "Furniture_Crude_Lantern", "Furniture_Crude_Torch", "Furniture_Lantern", "Furniture_Torch"
        });
        MATERIAL_CANDIDATES.put(BlockMaterial.CRATE, new String[]{
                "Furniture_Crude_Crate", "Furniture_Crate", "Furniture_Crude_Chest", "Wood_Oak_Planks"
        });
        MATERIAL_CANDIDATES.put(BlockMaterial.FARMLAND, new String[]{
                "Soil_Farmland", "Soil_Dirt_Tilled", "Soil_Dirt", "Soil_Grass"
        });
        MATERIAL_CANDIDATES.put(BlockMaterial.ORE_BLOCK, new String[]{
                "Ore_Iron_Stone", "Ore_Copper_Stone", "Ore_Gold_Stone", "Rock_Stone_Cobble"
        });
        MATERIAL_CANDIDATES.put(BlockMaterial.FORGE, new String[]{
                "Bench_Furnace", "Furniture_Crude_Furnace", "Rock_Basalt_Brick", "Rock_Stone_Brick"
        });
        MATERIAL_CANDIDATES.put(BlockMaterial.BANNER, new String[]{
                "Furniture_Crude_Banner", "Wood_Oak_Fence", "Wood_Oak_Trunk"
        });
    }

    /**
     * Maps a colony stage to a monotonic build tier (0 = unbuilt/dormant, 1..5 = buildable stages).
     */
    public static int buildTierOf(ColonyStage stage) {
        if (stage == null) {
            return 0;
        }
        return switch (stage) {
            case PIONEERS_ARRIVED -> 1;
            case REBUILDING_HALL -> 2;
            case BUILDING_WORKSHOPS -> 3;
            case ESTABLISHING_WAREHOUSE -> 4;
            case THRIVING_COLONY -> 5;
            default -> 0;
        };
    }

    /**
     * Plans only the newly unlocked physical block placements for {@code site}
     * strictly above {@code site.getLastBuiltStage()} (or all unlocked tiers if {@code forceRebuild}).
     */
    public List<BlockPlacement> planIncrementalBuild(ColonySite site, boolean forceRebuild) {
        int targetTier = buildTierOf(site.getStage());
        if (targetTier <= 0) {
            return List.of();
        }
        int alreadyBuiltTier = forceRebuild ? 0 : buildTierOf(site.getLastBuiltStage());
        if (targetTier <= alreadyBuiltTier) {
            return List.of();
        }

        List<BlockPlacement> placements = new ArrayList<>();
        for (int tier = alreadyBuiltTier + 1; tier <= targetTier; tier++) {
            switch (tier) {
                case 1 -> appendPioneersCamp(placements);
                case 2 -> appendTownHall(placements);
                case 3 -> appendSpecializationWorkshop(placements, site.getSpecialization());
                case 4 -> appendWarehouse(placements);
                case 5 -> appendThrivingDefensesAndCottages(placements);
                default -> {
                    // no-op
                }
            }
        }
        return placements;
    }

    /**
     * Plans and marks the site's {@code lastBuiltStage} without requiring a live World (useful for tests).
     */
    public List<BlockPlacement> planAndMarkBuilt(ColonySite site, boolean forceRebuild) {
        List<BlockPlacement> plan = planIncrementalBuild(site, forceRebuild);
        if (!plan.isEmpty()) {
            site.setLastBuiltStage(site.getStage());
        }
        return plan;
    }

    /**
     * Schedules incremental physical construction safely on the Hytale {@link World} thread.
     */
    public int materializeIncremental(World world, ColonySite site, boolean forceRebuild) {
        List<BlockPlacement> plan = planIncrementalBuild(site, forceRebuild);
        if (plan.isEmpty()) {
            return 0;
        }
        if (world == null) {
            return 0;
        }

        ColonyStage targetStage = site.getStage();
        world.execute(() -> {
            int surfaceY = resolveSurfaceY(world, site.getX(), site.getZ(), site.getY());
            site.setY(surfaceY);

            Map<BlockMaterial, ResolvedBlock> palette = resolvePalette();
            ChunkStore chunkStore = world.getChunkStore();

            int placed = 0;
            for (BlockPlacement bp : plan) {
                ResolvedBlock resolved = palette.get(bp.material());
                if (resolved == null) {
                    continue;
                }
                int bx = site.getX() + bp.dx();
                int by = surfaceY + bp.dy();
                int bz = site.getZ() + bp.dz();
                Ref<ChunkStore> sectionRef = chunkStore.getChunkSectionReferenceAtBlock(bx, by, bz);
                if (sectionRef != null && sectionRef.isValid()) {
                    BlockOperations.setBlock(
                            chunkStore,
                            sectionRef,
                            bx, by, bz,
                            resolved.index(),
                            resolved.blockType(),
                            0, 0, 0
                    );
                    placed++;
                }
            }
            if (placed > 0) {
                site.setLastBuiltStage(targetStage);
            }
        });
        return plan.size();
    }

    /**
     * Resolves terrain surface height at (x, z) from Hytale 0.8.3 {@link HeightmapColumn}.
     */
    public static int resolveSurfaceY(World world, int x, int z, int fallbackY) {
        if (world == null) {
            return fallbackY;
        }
        try {
            ChunkStore chunkStore = world.getChunkStore();
            long chunkIndex = ChunkUtil.indexChunkFromBlock(x, z);
            HeightmapColumn hm = chunkStore.getChunkComponent(chunkIndex, HeightmapColumn.getComponentType());
            if (hm != null) {
                int localX = x & ChunkUtil.SIZE_MASK;
                int localZ = z & ChunkUtil.SIZE_MASK;
                int colHeight = hm.getCollisionHeight(localX, localZ);
                if (colHeight != HeightmapColumn.NO_HEIGHT && colHeight > 0 && colHeight < 300) {
                    return colHeight;
                }
            }
        } catch (RuntimeException ignored) {
            // Fall back cleanly if chunk is not yet resident
        }
        return fallbackY;
    }

    private Map<BlockMaterial, ResolvedBlock> resolvePalette() {
        Map<BlockMaterial, ResolvedBlock> resolved = new EnumMap<>(BlockMaterial.class);
        BlockTypeAssetMap<String, BlockType> assetMap = BlockType.getAssetMap();
        if (assetMap == null) {
            return resolved;
        }

        for (BlockMaterial material : BlockMaterial.values()) {
            if (material == BlockMaterial.AIR) {
                BlockType empty = BlockType.EMPTY;
                resolved.put(material, new ResolvedBlock(BlockType.EMPTY_ID, empty));
                continue;
            }
            ResolvedBlock found = findFirstValidBlock(assetMap, MATERIAL_CANDIDATES.get(material));
            if (found == null) {
                found = findByKeywordFallback(assetMap, material);
            }
            if (found != null) {
                resolved.put(material, found);
            }
        }
        return resolved;
    }

    private ResolvedBlock findFirstValidBlock(BlockTypeAssetMap<String, BlockType> assetMap, String[] candidates) {
        if (candidates == null) {
            return null;
        }
        for (String id : candidates) {
            int idx = assetMap.getIndex(id);
            if (idx > 0) {
                BlockType bt = assetMap.getAsset(idx);
                if (bt != null) {
                    return new ResolvedBlock(idx, bt);
                }
            }
        }
        return null;
    }

    private ResolvedBlock findByKeywordFallback(BlockTypeAssetMap<String, BlockType> assetMap, BlockMaterial material) {
        String keyword = switch (material) {
            case STONE_FLOOR, STONE_WALL -> "stone";
            case WOOD_PLANK, ROOF -> "plank";
            case WOOD_LOG -> "trunk";
            case FENCE -> "fence";
            case LANTERN -> "lantern";
            case CRATE -> "crate";
            case FARMLAND -> "soil";
            case ORE_BLOCK -> "ore";
            case FORGE -> "furnace";
            case BANNER -> "banner";
            case AIR -> "";
        };
        if (keyword.isEmpty()) {
            return null;
        }
        for (Map.Entry<String, BlockType> entry : assetMap.getAssetMap().entrySet()) {
            String key = entry.getKey();
            if (key != null && key.toLowerCase(Locale.ROOT).contains(keyword)) {
                int idx = assetMap.getIndex(key);
                if (idx > 0 && entry.getValue() != null) {
                    return new ResolvedBlock(idx, entry.getValue());
                }
            }
        }
        return null;
    }

    // -------------------------------------------------------------------------
    // Stage Blueprints (100% original procedural layouts)
    // -------------------------------------------------------------------------

    private void appendPioneersCamp(List<BlockPlacement> out) {
        // 7x7 cleared camp pad + central beacon + banner post + supply crates
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                out.add(new BlockPlacement(dx, 0, dz, BlockMaterial.STONE_FLOOR));
                for (int dy = 1; dy <= 4; dy++) {
                    out.add(new BlockPlacement(dx, dy, dz, BlockMaterial.AIR));
                }
            }
        }
        // Central hearth pedestal & lantern beacon
        out.add(new BlockPlacement(0, 1, 0, BlockMaterial.STONE_WALL));
        out.add(new BlockPlacement(0, 2, 0, BlockMaterial.LANTERN));
        // Banner post
        out.add(new BlockPlacement(-2, 1, -2, BlockMaterial.WOOD_LOG));
        out.add(new BlockPlacement(-2, 2, -2, BlockMaterial.WOOD_LOG));
        out.add(new BlockPlacement(-2, 3, -2, BlockMaterial.BANNER));
        // Pioneer supply crates
        out.add(new BlockPlacement(2, 1, -2, BlockMaterial.CRATE));
        out.add(new BlockPlacement(2, 1, -1, BlockMaterial.CRATE));
        out.add(new BlockPlacement(-2, 1, 2, BlockMaterial.CRATE));
    }

    private void appendTownHall(List<BlockPlacement> out) {
        // 9x6x9 stone & timber Town Hall centered at (0, 0, 0)
        int half = 4;
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                out.add(new BlockPlacement(dx, 0, dz, BlockMaterial.STONE_FLOOR));
                for (int dy = 1; dy <= 6; dy++) {
                    out.add(new BlockPlacement(dx, dy, dz, BlockMaterial.AIR));
                }
            }
        }
        for (int dy = 1; dy <= 4; dy++) {
            for (int dx = -half; dx <= half; dx++) {
                for (int dz = -half; dz <= half; dz++) {
                    boolean border = (Math.abs(dx) == half || Math.abs(dz) == half);
                    if (!border) {
                        continue;
                    }
                    // Open 3-wide, 3-tall doorway on +Z south face
                    if (dz == half && Math.abs(dx) <= 1 && dy <= 3) {
                        continue;
                    }
                    boolean corner = (Math.abs(dx) == half && Math.abs(dz) == half);
                    BlockMaterial mat = corner
                            ? BlockMaterial.WOOD_LOG
                            : (dy == 1 ? BlockMaterial.STONE_WALL : BlockMaterial.WOOD_PLANK);
                    out.add(new BlockPlacement(dx, dy, dz, mat));
                }
            }
        }
        // Stepped roof
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                out.add(new BlockPlacement(dx, 5, dz, BlockMaterial.ROOF));
            }
        }
        for (int dx = -(half - 1); dx <= (half - 1); dx++) {
            for (int dz = -(half - 1); dz <= (half - 1); dz++) {
                out.add(new BlockPlacement(dx, 6, dz, BlockMaterial.ROOF));
            }
        }
        // Interior hearth, lanterns & banners
        out.add(new BlockPlacement(0, 1, -2, BlockMaterial.FORGE));
        out.add(new BlockPlacement(-2, 1, -2, BlockMaterial.LANTERN));
        out.add(new BlockPlacement(2, 1, -2, BlockMaterial.LANTERN));
        out.add(new BlockPlacement(-2, 2, half + 1, BlockMaterial.LANTERN));
        out.add(new BlockPlacement(2, 2, half + 1, BlockMaterial.LANTERN));
    }

    private void appendSpecializationWorkshop(List<BlockPlacement> out, ColonySpecialization spec) {
        int ox = 11;
        int oz = 0;
        switch (spec) {
            case FARMING -> {
                // 7x7 fenced farmland plot
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        boolean border = Math.abs(dx) == 3 || Math.abs(dz) == 3;
                        out.add(new BlockPlacement(ox + dx, 0, oz + dz,
                                border ? BlockMaterial.STONE_FLOOR : BlockMaterial.FARMLAND));
                        out.add(new BlockPlacement(ox + dx, 1, oz + dz, BlockMaterial.AIR));
                        if (border && !(dx == -3 && dz == 0)) {
                            out.add(new BlockPlacement(ox + dx, 1, oz + dz, BlockMaterial.FENCE));
                        }
                    }
                }
                out.add(new BlockPlacement(ox - 3, 2, oz - 3, BlockMaterial.LANTERN));
                out.add(new BlockPlacement(ox + 3, 2, oz + 3, BlockMaterial.LANTERN));
                out.add(new BlockPlacement(ox + 2, 1, oz - 2, BlockMaterial.CRATE));
            }
            case MINING -> {
                // Minehead timber arch + ore stockpile
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        out.add(new BlockPlacement(ox + dx, 0, oz + dz, BlockMaterial.STONE_FLOOR));
                        for (int dy = 1; dy <= 4; dy++) {
                            out.add(new BlockPlacement(ox + dx, dy, oz + dz, BlockMaterial.AIR));
                        }
                    }
                }
                for (int dy = 1; dy <= 3; dy++) {
                    out.add(new BlockPlacement(ox - 2, dy, oz - 2, BlockMaterial.WOOD_LOG));
                    out.add(new BlockPlacement(ox + 2, dy, oz - 2, BlockMaterial.WOOD_LOG));
                }
                for (int dx = -2; dx <= 2; dx++) {
                    out.add(new BlockPlacement(ox + dx, 4, oz - 2, BlockMaterial.WOOD_LOG));
                }
                out.add(new BlockPlacement(ox - 1, 1, oz + 1, BlockMaterial.ORE_BLOCK));
                out.add(new BlockPlacement(ox, 1, oz + 1, BlockMaterial.ORE_BLOCK));
                out.add(new BlockPlacement(ox, 2, oz + 1, BlockMaterial.ORE_BLOCK));
                out.add(new BlockPlacement(ox + 2, 1, oz + 2, BlockMaterial.CRATE));
                out.add(new BlockPlacement(ox, 3, oz - 1, BlockMaterial.LANTERN));
            }
            case LOGGING -> {
                // Timber yard & sawmill frame
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        out.add(new BlockPlacement(ox + dx, 0, oz + dz, BlockMaterial.WOOD_PLANK));
                        for (int dy = 1; dy <= 3; dy++) {
                            out.add(new BlockPlacement(ox + dx, dy, oz + dz, BlockMaterial.AIR));
                        }
                    }
                }
                for (int dx = -2; dx <= 2; dx++) {
                    out.add(new BlockPlacement(ox + dx, 1, oz - 2, BlockMaterial.WOOD_LOG));
                    out.add(new BlockPlacement(ox + dx, 1, oz + 2, BlockMaterial.WOOD_LOG));
                }
                out.add(new BlockPlacement(ox - 1, 2, oz - 2, BlockMaterial.WOOD_LOG));
                out.add(new BlockPlacement(ox, 2, oz - 2, BlockMaterial.WOOD_LOG));
                out.add(new BlockPlacement(ox + 2, 1, oz, BlockMaterial.CRATE));
                out.add(new BlockPlacement(ox - 3, 2, oz, BlockMaterial.LANTERN));
            }
            case SMITHING -> {
                // Stone forge with chimney stack
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        out.add(new BlockPlacement(ox + dx, 0, oz + dz, BlockMaterial.STONE_FLOOR));
                        for (int dy = 1; dy <= 5; dy++) {
                            out.add(new BlockPlacement(ox + dx, dy, oz + dz, BlockMaterial.AIR));
                        }
                    }
                }
                for (int dy = 1; dy <= 5; dy++) {
                    out.add(new BlockPlacement(ox + 2, dy, oz - 2, BlockMaterial.STONE_WALL));
                    out.add(new BlockPlacement(ox + 1, dy, oz - 2, BlockMaterial.STONE_WALL));
                }
                out.add(new BlockPlacement(ox, 1, oz - 1, BlockMaterial.FORGE));
                out.add(new BlockPlacement(ox - 2, 1, oz + 1, BlockMaterial.ORE_BLOCK));
                out.add(new BlockPlacement(ox - 2, 1, oz + 2, BlockMaterial.CRATE));
                out.add(new BlockPlacement(ox + 2, 2, oz + 2, BlockMaterial.LANTERN));
            }
            case TRADE_HUB -> {
                // Twin covered market stalls
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        out.add(new BlockPlacement(ox + dx, 0, oz + dz, BlockMaterial.STONE_FLOOR));
                        for (int dy = 1; dy <= 4; dy++) {
                            out.add(new BlockPlacement(ox + dx, dy, oz + dz, BlockMaterial.AIR));
                        }
                    }
                }
                for (int stallZ : new int[]{-2, 2}) {
                    out.add(new BlockPlacement(ox - 2, 1, oz + stallZ, BlockMaterial.WOOD_LOG));
                    out.add(new BlockPlacement(ox - 2, 2, oz + stallZ, BlockMaterial.WOOD_LOG));
                    out.add(new BlockPlacement(ox + 2, 1, oz + stallZ, BlockMaterial.WOOD_LOG));
                    out.add(new BlockPlacement(ox + 2, 2, oz + stallZ, BlockMaterial.WOOD_LOG));
                    for (int dx = -2; dx <= 2; dx++) {
                        out.add(new BlockPlacement(ox + dx, 3, oz + stallZ, BlockMaterial.ROOF));
                    }
                    out.add(new BlockPlacement(ox - 1, 1, oz + stallZ, BlockMaterial.CRATE));
                    out.add(new BlockPlacement(ox + 1, 1, oz + stallZ, BlockMaterial.CRATE));
                }
                out.add(new BlockPlacement(ox, 1, oz, BlockMaterial.BANNER));
                out.add(new BlockPlacement(ox, 2, oz, BlockMaterial.LANTERN));
            }
            case MIXED -> {
                // Paved craft plaza
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        out.add(new BlockPlacement(ox + dx, 0, oz + dz, BlockMaterial.STONE_FLOOR));
                        for (int dy = 1; dy <= 3; dy++) {
                            out.add(new BlockPlacement(ox + dx, dy, oz + dz, BlockMaterial.AIR));
                        }
                    }
                }
                out.add(new BlockPlacement(ox, 1, oz, BlockMaterial.STONE_WALL));
                out.add(new BlockPlacement(ox, 2, oz, BlockMaterial.LANTERN));
                out.add(new BlockPlacement(ox - 2, 1, oz - 2, BlockMaterial.CRATE));
                out.add(new BlockPlacement(ox + 2, 1, oz - 2, BlockMaterial.FORGE));
                out.add(new BlockPlacement(ox + 2, 1, oz + 2, BlockMaterial.WOOD_LOG));
            }
        }
    }

    private void appendWarehouse(List<BlockPlacement> out) {
        // 7x5x7 timber/stone Warehouse at (-10, 0, 0)
        int ox = -10;
        int oz = 0;
        int half = 3;
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                out.add(new BlockPlacement(ox + dx, 0, oz + dz, BlockMaterial.STONE_FLOOR));
                for (int dy = 1; dy <= 5; dy++) {
                    out.add(new BlockPlacement(ox + dx, dy, oz + dz, BlockMaterial.AIR));
                }
            }
        }
        for (int dy = 1; dy <= 3; dy++) {
            for (int dx = -half; dx <= half; dx++) {
                for (int dz = -half; dz <= half; dz++) {
                    boolean border = Math.abs(dx) == half || Math.abs(dz) == half;
                    if (!border) {
                        continue;
                    }
                    // Door facing the Town Hall (+X)
                    if (dx == half && Math.abs(dz) <= 1 && dy <= 2) {
                        continue;
                    }
                    boolean corner = Math.abs(dx) == half && Math.abs(dz) == half;
                    out.add(new BlockPlacement(ox + dx, dy, oz + dz,
                            corner ? BlockMaterial.WOOD_LOG : BlockMaterial.WOOD_PLANK));
                }
            }
        }
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                out.add(new BlockPlacement(ox + dx, 4, oz + dz, BlockMaterial.ROOF));
            }
        }
        // Interior supply crates
        out.add(new BlockPlacement(ox - 2, 1, oz - 2, BlockMaterial.CRATE));
        out.add(new BlockPlacement(ox - 2, 2, oz - 2, BlockMaterial.CRATE));
        out.add(new BlockPlacement(ox - 2, 1, oz + 2, BlockMaterial.CRATE));
        out.add(new BlockPlacement(ox, 1, oz - 2, BlockMaterial.CRATE));
        out.add(new BlockPlacement(ox, 1, oz, BlockMaterial.LANTERN));
    }

    private void appendThrivingDefensesAndCottages(List<BlockPlacement> out) {
        // 4 perimeter watchtower / palisade corner posts at radius 15
        int[][] towers = {{-15, -15}, {15, -15}, {-15, 15}, {15, 15}};
        for (int[] t : towers) {
            int tx = t[0];
            int tz = t[1];
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    out.add(new BlockPlacement(tx + dx, 0, tz + dz, BlockMaterial.STONE_FLOOR));
                }
            }
            for (int dy = 1; dy <= 5; dy++) {
                out.add(new BlockPlacement(tx, dy, tz, BlockMaterial.WOOD_LOG));
            }
            out.add(new BlockPlacement(tx, 6, tz, BlockMaterial.LANTERN));
            out.add(new BlockPlacement(tx - 1, 1, tz, BlockMaterial.FENCE));
            out.add(new BlockPlacement(tx + 1, 1, tz, BlockMaterial.FENCE));
            out.add(new BlockPlacement(tx, 1, tz - 1, BlockMaterial.FENCE));
            out.add(new BlockPlacement(tx, 1, tz + 1, BlockMaterial.FENCE));
        }

        // 2 settler cottages at (0, +12) and (0, -12)
        appendCottage(out, 0, 12);
        appendCottage(out, 0, -12);
    }

    private void appendCottage(List<BlockPlacement> out, int ox, int oz) {
        int half = 2;
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                out.add(new BlockPlacement(ox + dx, 0, oz + dz, BlockMaterial.WOOD_PLANK));
                for (int dy = 1; dy <= 4; dy++) {
                    out.add(new BlockPlacement(ox + dx, dy, oz + dz, BlockMaterial.AIR));
                }
            }
        }
        for (int dy = 1; dy <= 3; dy++) {
            for (int dx = -half; dx <= half; dx++) {
                for (int dz = -half; dz <= half; dz++) {
                    boolean border = Math.abs(dx) == half || Math.abs(dz) == half;
                    if (!border) {
                        continue;
                    }
                    int doorZ = oz > 0 ? -half : half;
                    if (dz == doorZ && dx == 0 && dy <= 2) {
                        continue;
                    }
                    boolean corner = Math.abs(dx) == half && Math.abs(dz) == half;
                    out.add(new BlockPlacement(ox + dx, dy, oz + dz,
                            corner ? BlockMaterial.WOOD_LOG : BlockMaterial.WOOD_PLANK));
                }
            }
        }
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                out.add(new BlockPlacement(ox + dx, 4, oz + dz, BlockMaterial.ROOF));
            }
        }
        out.add(new BlockPlacement(ox, 1, oz, BlockMaterial.LANTERN));
    }
}
