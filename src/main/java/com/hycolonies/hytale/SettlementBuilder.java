package com.hycolonies.hytale;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.building.BlueprintBlock;
import com.hycolonies.core.building.BlockFacing;
import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.NativeBlockPalette;
import com.hycolonies.core.building.RoofPieceFootprint;
import com.hycolonies.core.building.BuildingManager;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.FootprintBox;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyStage;
import com.hypixel.hytale.assetstore.map.BlockTypeAssetMap;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.RotationTuple;
import com.hypixel.hytale.server.core.universe.world.chunk.BlockOperations;
import com.hypixel.hytale.server.core.universe.world.connectedblocks.ConnectedBlocksUtil;
import org.joml.Vector3i;
import com.hypixel.hytale.server.core.universe.world.chunk.heightmap.HeightmapColumn;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Incremental physical settlement builder for Hytale 0.8.x.
 * Generates stage-by-stage blueprints and materializes them safely on the World thread
 * via {@link BlockOperations#setBlock} while tracking {@link ColonySite#getLastBuiltStage()}.
 */
public class SettlementBuilder {

    private com.hycolonies.core.ColonyWorldRegistry colonyRegistry;
    private final java.util.Set<String> embankmentColumns = new java.util.HashSet<>();

    public void setColonyRegistry(com.hycolonies.core.ColonyWorldRegistry registry) {
        this.colonyRegistry = registry;
    }


    public enum BlockMaterial {
        AIR,
        STONE_FLOOR,
        STONE_WALL,
        WOOD_PLANK,
        WOOD_LOG,
        ROOF,
        ROOF_STEEP,
        ROOF_SHALLOW,
        ROOF_FLAT,
        FENCE,
        LANTERN,
        CRATE,
        CHEST,
        CAMPFIRE,
        FARMLAND,
        ORE_BLOCK,
        FORGE,
        BANNER,
        GLASS,
        ROOF_SLATE,
        ROOF_SLATE_STEEP,
        ROOF_SLATE_SHALLOW,
        ROOF_SLATE_FLAT,
        HAY_BALE,
        FLOWER_BED,
        LEAVES,
        PATH,
        PLASTER,
        DOOR,
        BED_CRUDE, BED, TABLE, CHAIR, STOOL, SHELF, BOOKCASE, BARREL, WARDROBE,
        BUILDER_BENCH, WORKBENCH, SAW_BENCH, FARM_BENCH, MAP, RUG, CANDLE, PLANTER, COUNTER, TAVERN_BENCH, MUG,
        STAIRS_STONE, STAIRS_WOOD, SLAB_STONE, SIGN,
        PLASTER_TIMBER, WOOD_BEAM, WOOD_BRANCH, WOOD_HALF, ROOF_HOLLOW,
        STONE_WALL_THIN, STONE_BRICK_MOSSY, STONE_COBBLE_MOSSY,
        VINE_WALL, VINE_HANG, MOSS_RUG, BUSH, FERN, GRASS_TALL, WALL_LANTERN,
        WINDOW_TAVERN, ROOF_REDWOOD, ROOF_REDWOOD_STEEP, ROOF_REDWOOD_HOLLOW,
        BEAM_GOLDENWOOD, FENCE_GOLDENWOOD,
        PILLAR_STONE_BASE, PILLAR_STONE_MIDDLE, STONE_BRICK_WALL, SANDSTONE_RED_WALL,
        RUNIC_TEAL_BRICK, RUNIC_TEAL_HALF, STAIRS_RUNIC_TEAL,
        LANTERN_CEILING, IRON_BARS, FLOWER_RED, FLOWER_BLUE, FLOWER_YELLOW, GRAVEL, GRAVEL_MOSSY
    }

    public record BlockPlacement(int dx, int dy, int dz, BlockMaterial material) {
    }

    private record ResolvedBlock(int index, BlockType blockType) {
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
            int surfaceY = resolveSiteAnchorYOnce(world, site);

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
                var banners = com.hycolonies.hytale.map.ColonyIdentityRuntime.banners();
                if (banners != null) {
                    banners.update(world, site);
                }
            }
        });
        return plan.size();
    }

    /**
     * Resolves terrain surface height at (x, z) from Hytale 0.8.3 {@link HeightmapColumn}.
     */
    /**
     * Creates a live {@link BuildingManager.BlockReader} backed by Hytale 0.8.3's {@link ChunkStore}
     * and {@link BlockSection} so upgrade scans inspect real world blocks without ever demolishing
     * non-whitelisted player blocks.
     */
    public static BuildingManager.BlockReader createWorldBlockReader(World world) {
        if (world == null) {
            return BuildingManager.EMPTY_WORLD_READER;
        }
        ChunkStore chunkStore = world.getChunkStore();
        BlockTypeAssetMap<String, BlockType> assetMap = BlockType.getAssetMap();
        return (x, y, z) -> {
            try {
                Ref<ChunkStore> sectionRef = chunkStore.getChunkSectionReferenceAtBlock(x, y, z);
                if (sectionRef == null || !sectionRef.isValid()) {
                    return "Empty";
                }
                BlockSection blockSection = chunkStore.getStore().getComponent(sectionRef, BlockSection.getComponentType());
                if (blockSection == null) {
                    return "Empty";
                }
                int id = blockSection.get(x & ChunkUtil.SIZE_MASK, y & ChunkUtil.SIZE_MASK, z & ChunkUtil.SIZE_MASK);
                if (id <= 0 || id == BlockType.EMPTY_ID || assetMap == null) {
                    return "Empty";
                }
                BlockType bt = assetMap.getAsset(id);
                return bt != null && bt.getId() != null ? bt.getId() : "Empty";
            } catch (RuntimeException ignored) {
                return "Empty";
            }
        };
    }

    /**
     * Materializes a hand-designed {@link BuildingBlueprint} level for {@code building} into the world.
     */
    public int materializeBuilding(World world, ColonyBuilding building, BuildingBlueprint blueprint, int level) {
        if (world == null || building == null || blueprint == null || level <= 0) {
            return 0;
        }
        List<BlueprintBlock> blocks = com.hycolonies.core.building.PanelOrientation.orient(blueprint.transformedBlocks(level, building.getRotationSteps(), building.isMirrored()));
        if (blocks.isEmpty()) {
            return 0;
        }
        world.execute(() -> materializeBuildingOnWorldThread(world, building, blueprint, level));
        return blocks.size();
    }

    /**
     * Synchronously materializes {@code blueprint} at {@code level} on the live {@link World} thread.
     * Uses the building's stored anchor Y once resolved so re-materializing or upgrading is idempotent.
     */
    public int materializeBuildingOnWorldThread(World world, ColonyBuilding building, BuildingBlueprint blueprint, int level) {
        if (world == null || building == null || blueprint == null || level <= 0) {
            return 0;
        }
        List<BlueprintBlock> blocks = com.hycolonies.core.building.PanelOrientation.orient(blueprint.transformedBlocks(level, building.getRotationSteps(), building.isMirrored()));
        if (blocks.isEmpty()) {
            return 0;
        }
        int baseY = resolveBuildingAnchorYOnce(world, building);
        Map<BlockMaterial, ResolvedBlock> palette = resolvePalette();
        ChunkStore chunkStore = world.getChunkStore();
        int placed = 0;
        clearVegetationInFootprint(world, building, blueprint, level, baseY);
        fillFoundationAndEntranceSteps(world, building, blueprint, level, baseY);
        java.util.Set<String> reserved = com.hycolonies.core.building.PhysicalBuilderEngine.reservedFurnitureCells(blocks);
        // Beds go last: a later block written into one of the bed's filler cells makes the engine
        // remove the bed root, which left the Casa Nv4 bed cell empty in 0.1.4.
        List<BlueprintBlock> ordered = new java.util.ArrayList<>(blocks.size());
        List<BlueprintBlock> beds = new java.util.ArrayList<>();
        for (BlueprintBlock b : blocks) {
            if (com.hycolonies.core.building.FurnitureFootprint.isBed(b.material())) {
                beds.add(b);
            } else {
                ordered.add(b);
            }
        }
        ordered.addAll(beds);
        java.util.List<BlueprintBlock> foliageBlocks = new java.util.ArrayList<>();
        ordered.removeIf(b -> {
            if (b.material() != null && b.material().isBlueprintFoliage()) {
                foliageBlocks.add(b);
                return true;
            }
            return false;
        });
        beds.removeIf(b -> {
            if (b.material() != null && b.material().isBlueprintFoliage()) {
                foliageBlocks.add(b);
                return true;
            }
            return false;
        });
        ordered.addAll(foliageBlocks);
        for (BlueprintBlock b : ordered) {
            if (!com.hycolonies.core.building.FurnitureFootprint.isFurniture(b.material())
                    && reserved.contains(b.dx() + "," + b.dy() + "," + b.dz())) {
                continue;
            }
            BlockMaterial mat = mapBlueprintMaterial(b.material());
            ResolvedBlock resolved = palette.get(mat);
            if (resolved == null) {
                continue;
            }
            int rotationIndex = b.nativeRotationIndex();
            int bx = building.getAnchorX() + b.dx();
            int by = baseY + b.dy();
            int bz = building.getAnchorZ() + b.dz();
            int placeIndex = resolved.index();
            BlockType placeType = resolved.blockType();
            if (b.material() == BlueprintMaterial.BANNER) {
                var banner = com.hycolonies.hytale.flag.ColonyBannerBlocks.resolveFor(bx, bz);
                if (banner != null) {
                    placeIndex = banner.index();
                    placeType = banner.blockType();
                }
            }
            Ref<ChunkStore> sectionRef = chunkStore.getChunkSectionReferenceAtBlock(bx, by, bz);
            if (sectionRef != null && sectionRef.isValid()) {
                boolean ok = BlockOperations.setBlock(
                        chunkStore,
                        sectionRef,
                        bx, by, bz,
                        placeIndex,
                        placeType,
                        rotationIndex, 0, placementSettings(b.material())
                );
                if (ok) {
                    placed++;
                    if (RoofPieceFootprint.isRoof(b.material())) {
                        refreshConnectedRoof(chunkStore, sectionRef, bx, by, bz, resolved.index(), rotationIndex);
                    }
                }
            }
        }
        if (building.getType() != null && building.getType().isResidential()) {
            var plate = com.hycolonies.core.housing.HouseNameplateSpot.spot(building);
            if (plate != null && !plate.fromBlueprint()) {
                placeSingleBlueprintBlock(world, plate.x(), plate.y(), plate.z(), BlueprintMaterial.SIGN, plate.facing());
            }
        }
        return placed;
    }


    /** setBlock settings bit 8: do not write the block's filler cells. */
    static final int SETTINGS_NO_FILLERS = 8;

    /**
     * Beds are placed without filler cells. The village bed hitbox spans about 2x3 columns and 2 rows
     * of height, far beyond the 1x2 footprint the blueprints reserve, so its fillers would overwrite
     * neighbouring furniture and walls, and any later write into a filler removes the bed itself.
     * The model still renders at full size from the anchor cell.
     */
    public static int placementSettings(BlueprintMaterial material) {
        return com.hycolonies.core.building.FurnitureFootprint.isBed(material) ? SETTINGS_NO_FILLERS : 0;
    }

    public static int nativeRotationIndex(BlueprintMaterial material, BlockFacing facing) {

        if (material == BlueprintMaterial.STAIRS_STONE || material == BlueprintMaterial.STAIRS_WOOD || material == BlueprintMaterial.STAIRS_RUNIC_TEAL) {
            return BlockFacing.nativeStairRotationIndex(facing);
        }
        if (material == BlueprintMaterial.WOOD_LOG || material == BlueprintMaterial.WOOD_BEAM || material == BlueprintMaterial.BEAM_GOLDENWOOD) {
            if (facing == BlockFacing.AXIS_X) {
                return 5;
            }
            if (facing == BlockFacing.AXIS_Z) {
                return 4;
            }
            return 0;
        }
        if (material == BlueprintMaterial.WOOD_HALF || material == BlueprintMaterial.RUNIC_TEAL_HALF) {
            return facing == BlockFacing.TOP ? 8 : 0;
        }
        if (material == BlueprintMaterial.WOOD_BRANCH || material == BlueprintMaterial.VINE_WALL) {
            return BlockFacing.nativeRoofRotationIndex(facing);
        }
        return BlockFacing.nativeRoofRotationIndex(facing);
    }

    /**
     * Removes terrain vegetation (grass, flowers, bushes, ferns, saplings, moss, crops...) inside the
     * building footprint and its height, including blueprint air cells, before blocks are placed.
     * Never touches cells outside the footprint. Runs on the world thread.
     */
    int clearVegetationInFootprint(World world, ColonyBuilding building, BuildingBlueprint blueprint, int level, int baseY) {
        if (world == null || building == null || blueprint == null) {
            return 0;
        }
        building.syncSavedBoundsFromBlueprint();
        FootprintBox box = building.getFootprint();
        int top = baseY + Math.max(1, blueprint.getMaxHeight()); // all blueprint heights plus 1 above the top
        java.util.Set<String> solid = blueprintSolidCells(building, blueprint, level, baseY);
        java.util.Set<String> foliage = blueprintFoliageCells(building, blueprint, level, baseY);
        ChunkStore chunkStore = world.getChunkStore();
        BlockTypeAssetMap<String, BlockType> assetMap = BlockType.getAssetMap();
        int cleared = 0;
        for (int y = baseY; y <= top; y++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                for (int x = box.minX(); x <= box.maxX(); x++) {
                    Ref<ChunkStore> sectionRef = chunkStore.getChunkSectionReferenceAtBlock(x, y, z);
                    if (sectionRef == null || !sectionRef.isValid()) {
                        continue;
                    }
                    BlockSection sec = chunkStore.getStore().getComponent(sectionRef, BlockSection.getComponentType());
                    if (sec == null) {
                        continue;
                    }
                    int lx = x & ChunkUtil.SIZE_MASK;
                    int ly = y & ChunkUtil.SIZE_MASK;
                    int lz = z & ChunkUtil.SIZE_MASK;
                    int id = sec.get(lx, ly, lz);
                    if (id <= 0 || id == BlockType.EMPTY_ID || assetMap == null) {
                        continue;
                    }
                    BlockType bt = assetMap.getAsset(id);
                    String bid = bt != null ? bt.getId() : null;
                    boolean vegetation = com.hycolonies.core.building.VegetationClearing.isVegetation(bid)
                            || com.hycolonies.core.building.VegetationClearing.isPlantOrLeaves(bid);
                    boolean airCell = !solid.contains(x + "," + y + "," + z);
                    if (foliage.contains(x + "," + y + "," + z)) {
                        continue;
                    }
                    // Vegetation anywhere in the volume, including filler cells of tall plants and furniture.
                    // Blueprint air cells (".") become real air: any leftover terrain block there is removed.
                    if (!vegetation && !airCell) {
                        continue;
                    }
                    if (!vegetation && airCell && isColonyKeptBlock(bid)) {
                        continue;
                    }
                    if (BlockOperations.setBlock(chunkStore, sectionRef, x, y, z, BlockType.EMPTY_ID, BlockType.EMPTY, 0, 0, 0)) {
                        cleared++;
                    }
                }
            }
        }
        cleared += clearOldRoofOutsideFootprint(world, box, baseY, top, assetMap);
        cleared += drainWaterInFootprint(world, building, blueprint, baseY);
        return cleared;
    }

    /** Blocks that belong to the colony and must not be wiped from blueprint air cells (banners, rugs). */

    private static java.util.Set<String> blueprintFoliageCells(ColonyBuilding building, BuildingBlueprint blueprint, int level, int baseY) {
        java.util.Set<String> out = new java.util.HashSet<>();
        for (BlueprintBlock b : blueprint.transformedBlocks(level, building.getRotationSteps(), building.isMirrored())) {
            if (b.material() != null && b.material().isBlueprintFoliage()) {
                out.add((building.getAnchorX() + b.dx()) + "," + (baseY + b.dy()) + "," + (building.getAnchorZ() + b.dz()));
            }
        }
        return out;
    }

    private static boolean isColonyKeptBlock(String id) {
        if (id == null) {
            return false;
        }
        String low = id.toLowerCase(java.util.Locale.ROOT);
        return low.contains("hycolonies") || low.contains("banner") || low.startsWith("plant_moss_rug");
    }

    public static java.util.Set<String> blueprintSolidCells(ColonyBuilding building, BuildingBlueprint blueprint, int level, int baseY) {
        java.util.Set<String> solid = new java.util.HashSet<>();
        List<BlueprintBlock> blocks = com.hycolonies.core.building.PanelOrientation.orient(blueprint.transformedBlocks(level, building.getRotationSteps(), building.isMirrored()));
        for (BlueprintBlock b : blocks) {
            if (b.material() == BlueprintMaterial.AIR) {
                continue;
            }
            int bx = building.getAnchorX() + b.dx();
            int by = baseY + b.dy();
            int bz = building.getAnchorZ() + b.dz();
            solid.add(bx + "," + by + "," + bz);
            // Furniture occupancy (the cell above a bed, beside a lantern) is not a blueprint block.
            // Marking those cells solid left the old roof in place after an upgrade or debugbuild.
            // Only the placed block and the filler cell of a multi-cell roof piece stay.
            int[] filler = com.hycolonies.core.building.RoofPieceFootprint.fillerCell(b);
            if (filler != null) {
                solid.add((building.getAnchorX() + filler[0]) + "," + (baseY + filler[1]) + "," + (building.getAnchorZ() + filler[2]));
            }
        }
        return solid;
    }


    /** Old roof pieces left one block outside the footprint by a previous blueprint. Never removes other blocks there. */
    private static int clearOldRoofOutsideFootprint(World world, FootprintBox box, int baseY, int top,
                                                    BlockTypeAssetMap<String, BlockType> assetMap) {
        if (world == null || box == null || assetMap == null) {
            return 0;
        }
        ChunkStore chunkStore = world.getChunkStore();
        int cleared = 0;
        for (int y = baseY; y <= top; y++) {
            for (int z = box.minZ() - 1; z <= box.maxZ() + 1; z++) {
                for (int x = box.minX() - 1; x <= box.maxX() + 1; x++) {
                    boolean outside = x < box.minX() || x > box.maxX() || z < box.minZ() || z > box.maxZ();
                    if (!outside) {
                        continue;
                    }
                    Ref<ChunkStore> sectionRef = chunkStore.getChunkSectionReferenceAtBlock(x, y, z);
                    if (sectionRef == null || !sectionRef.isValid()) {
                        continue;
                    }
                    BlockSection sec = chunkStore.getStore().getComponent(sectionRef, BlockSection.getComponentType());
                    if (sec == null) {
                        continue;
                    }
                    int id = sec.get(x & ChunkUtil.SIZE_MASK, y & ChunkUtil.SIZE_MASK, z & ChunkUtil.SIZE_MASK);
                    if (id <= 0 || id == BlockType.EMPTY_ID) {
                        continue;
                    }
                    BlockType bt = assetMap.getAsset(id);
                    String bid = bt != null ? bt.getId() : null;
                    if (bid == null || !bid.toLowerCase(java.util.Locale.ROOT).contains("roof")) {
                        continue;
                    }
                    if (BlockOperations.setBlock(chunkStore, sectionRef, x, y, z, BlockType.EMPTY_ID, BlockType.EMPTY, 0, 0, 0)) {
                        cleared++;
                    }
                }
            }
        }
        return cleared;
    }

    /**
     * Water in Hytale 0.8.3 lives in a separate fluid layer (FluidSection), not in the block layer.
     * Ids: Water, Water_Source, Water_Finite, Water_NoRegen, Water_Source_NoRegen.
     */
    public int drainWaterInFootprint(World world, ColonyBuilding building, BuildingBlueprint blueprint, int baseY) {
        if (world == null || building == null || blueprint == null) {
            return 0;
        }
        FootprintBox box = building.getFootprint();
        int top = baseY + Math.max(1, blueprint.getMaxHeight());
        ChunkStore chunkStore = world.getChunkStore();
        int drained = 0;
        for (int y = baseY - 1; y <= top; y++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                for (int x = box.minX(); x <= box.maxX(); x++) {
                    if (clearFluid(chunkStore, x, y, z)) {
                        drained++;
                    }
                }
            }
        }
        return drained;
    }

    private static boolean clearFluid(ChunkStore chunkStore, int x, int y, int z) {
        try {
            Ref<ChunkStore> sectionRef = chunkStore.getChunkSectionReferenceAtBlock(x, y, z);
            if (sectionRef == null || !sectionRef.isValid()) {
                return false;
            }
            com.hypixel.hytale.server.core.universe.world.chunk.section.FluidSection fs =
                    chunkStore.getStore().getComponent(sectionRef,
                            com.hypixel.hytale.server.core.universe.world.chunk.section.FluidSection.getComponentType());
            if (fs == null) {
                return false;
            }
            int id = fs.getFluidId(x & ChunkUtil.SIZE_MASK, y & ChunkUtil.SIZE_MASK, z & ChunkUtil.SIZE_MASK);
            if (id == com.hypixel.hytale.server.core.asset.type.fluid.Fluid.EMPTY_ID) {
                return false;
            }
            return fs.setFluid(x & ChunkUtil.SIZE_MASK, y & ChunkUtil.SIZE_MASK, z & ChunkUtil.SIZE_MASK,
                    com.hypixel.hytale.server.core.asset.type.fluid.Fluid.EMPTY, (byte) 0);
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static boolean hasFluid(World world, int x, int y, int z) {
        if (world == null) {
            return false;
        }
        String id = fluidIdAt(world.getChunkStore(), x, y, z);
        return id != null && !id.isBlank();
    }

    public static boolean isWaterFluidId(String id) {
        if (id == null) {
            return false;
        }
        return id.toLowerCase(java.util.Locale.ROOT).contains("water");
    }

    private static String fluidIdAt(ChunkStore chunkStore, int x, int y, int z) {
        try {
            Ref<ChunkStore> sectionRef = chunkStore.getChunkSectionReferenceAtBlock(x, y, z);
            if (sectionRef == null || !sectionRef.isValid()) {
                return null;
            }
            com.hypixel.hytale.server.core.universe.world.chunk.section.FluidSection fs =
                    chunkStore.getStore().getComponent(sectionRef,
                            com.hypixel.hytale.server.core.universe.world.chunk.section.FluidSection.getComponentType());
            if (fs == null) {
                return null;
            }
            int id = fs.getFluidId(x & ChunkUtil.SIZE_MASK, y & ChunkUtil.SIZE_MASK, z & ChunkUtil.SIZE_MASK);
            if (id == com.hypixel.hytale.server.core.asset.type.fluid.Fluid.EMPTY_ID) {
                return null;
            }
            var fluid = fs.getFluid(x & ChunkUtil.SIZE_MASK, y & ChunkUtil.SIZE_MASK, z & ChunkUtil.SIZE_MASK);
            return fluid != null ? fluid.getId() : "Water";
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * True when most columns of the footprint are deep water (water at the floor and at least one block below).
     */
    public boolean isMostlyDeepWater(World world, ColonyBuilding building, int baseY) {
        if (world == null || building == null) {
            return false;
        }
        return isMostlyDeepWater(world, building.getFootprint(), baseY);
    }

    public boolean isMostlyDeepWater(World world, FootprintBox box, int baseY) {
        if (world == null || box == null) {
            return false;
        }
        ChunkStore chunkStore = world.getChunkStore();
        int columns = 0;
        int deep = 0;
        for (int z = box.minZ(); z <= box.maxZ(); z++) {
            for (int x = box.minX(); x <= box.maxX(); x++) {
                columns++;
                boolean here = isWaterFluidId(fluidIdAt(chunkStore, x, baseY, z)) || isWaterFluidId(fluidIdAt(chunkStore, x, baseY + 1, z));
                boolean below = isWaterFluidId(fluidIdAt(chunkStore, x, baseY - 1, z)) || isWaterFluidId(fluidIdAt(chunkStore, x, baseY, z));
                if (here && below) {
                    deep++;
                }
            }
        }
        return columns > 0 && deep * 2 > columns;
    }

    static final int FOUNDATION_MAX_DEPTH = 12;

    private String readBlockId(ChunkStore chunkStore, int x, int y, int z) {
        try {
            Ref<ChunkStore> sectionRef = chunkStore.getChunkSectionReferenceAtBlock(x, y, z);
            if (sectionRef == null || !sectionRef.isValid()) {
                return "Empty";
            }
            BlockSection sec = chunkStore.getStore().getComponent(sectionRef, BlockSection.getComponentType());
            if (sec == null) {
                return "Empty";
            }
            int id = sec.get(x & ChunkUtil.SIZE_MASK, y & ChunkUtil.SIZE_MASK, z & ChunkUtil.SIZE_MASK);
            BlockTypeAssetMap<String, BlockType> assetMap = BlockType.getAssetMap();
            if (id <= 0 || id == BlockType.EMPTY_ID || assetMap == null) {
                return "Empty";
            }
            BlockType bt = assetMap.getAsset(id);
            return bt != null && bt.getId() != null ? bt.getId() : "Empty";
        } catch (RuntimeException e) {
            return "Empty";
        }
    }

    private static boolean isOpenForFoundation(String id) {
        return id == null || "Empty".equals(id) || "Empty".equalsIgnoreCase(id)
                || com.hycolonies.core.building.VegetationClearing.isVegetation(id)
                || id.toLowerCase(java.util.Locale.ROOT).contains("water");
    }

    private boolean placeResolved(ChunkStore chunkStore, Map<BlockMaterial, ResolvedBlock> palette, BlockMaterial mat,
                                  int x, int y, int z, int rotation) {
        ResolvedBlock r = palette.get(mat);
        if (r == null) {
            return false;
        }
        Ref<ChunkStore> sectionRef = chunkStore.getChunkSectionReferenceAtBlock(x, y, z);
        if (sectionRef == null || !sectionRef.isValid()) {
            return false;
        }
        return BlockOperations.setBlock(chunkStore, sectionRef, x, y, z, r.index(), r.blockType(), rotation, 0, 0);
    }

    /**
     * Fills empty columns under the footprint (below layer 0) down to the ground, up to
     * {@link #FOUNDATION_MAX_DEPTH} blocks, so a building on a slope or river bank is not left floating.
     * Then, if the ground in front of the door is lower than the floor, builds STAIRS_STONE steps from
     * the door down to that ground. Stair :FACE is the climb direction, toward the door.
     */
    public int fillFoundationAndEntranceSteps(World world, ColonyBuilding building, BuildingBlueprint blueprint,
                                              int level, int baseY) {
        if (world == null || building == null || blueprint == null) {
            return 0;
        }
        ChunkStore chunkStore = world.getChunkStore();
        Map<BlockMaterial, ResolvedBlock> palette = resolvePalette();
        FootprintBox box = building.getFootprint();
        int placed = 0;
        for (int z = box.minZ(); z <= box.maxZ(); z++) {
            for (int x = box.minX(); x <= box.maxX(); x++) {
                int solidTop = Integer.MIN_VALUE;
                for (int y = baseY - 1; y >= baseY - FOUNDATION_MAX_DEPTH; y--) {
                    if (!isOpenForFoundation(readBlockId(chunkStore, x, y, z))) {
                        solidTop = y;
                        break;
                    }
                }
                for (int y : com.hycolonies.core.building.FoundationPlan.fillYs(baseY, solidTop)) {
                    if (placeResolved(chunkStore, palette, BlockMaterial.STONE_FLOOR, x, y, z, 0)) {
                        placed++;
                    }
                }
            }
        }
        placed += buildEmbankment(world, building, baseY);
        placed += buildEntranceSteps(world, chunkStore, palette, building, blueprint, level, baseY);
        return placed;
    }


    /**
     * Embankment around the footprint after the stone foundation.
     * Rings 1..margin are filled up to the floor (baseY) with dirt, capped by the neighbouring biome surface.
     * Then the top drops toward natural ground. Free of material cost.
     */
    int buildEmbankment(World world, ColonyBuilding building, int baseY) {
        if (world == null || building == null) {
            return 0;
        }
        ChunkStore chunkStore = world.getChunkStore();
        FootprintBox box = building.getFootprint();
        String surface = sampleBiomeSurface(chunkStore, box, baseY);
        boolean tight = outerRingsBlocked(world, building, box, baseY);
        int margin = com.hycolonies.core.building.TerrainFillPlan.chooseMargin(tight);
        int step = com.hycolonies.core.building.TerrainFillPlan.chooseStep(tight);
        int placed = 0;
        String prefix = building.getId() + ":";
        embankmentColumns.removeIf(k -> k.startsWith(prefix));
        for (int ring = 1; ring <= com.hycolonies.core.building.TerrainFillPlan.MAX_RINGS; ring++) {
            int target = com.hycolonies.core.building.TerrainFillPlan.targetTop(baseY, ring, margin, step);
            boolean any = false;
            for (int z = box.minZ() - ring; z <= box.maxZ() + ring; z++) {
                for (int x = box.minX() - ring; x <= box.maxX() + ring; x++) {
                    if (com.hycolonies.core.building.TerrainFillPlan.ringOf(box, x, z) != ring) {
                        continue;
                    }
                    if (blockedForEmbankment(world, building, x, z, baseY, target, ring)) {
                        continue;
                    }
                    int naturalTop = naturalTop(chunkStore, x, z, baseY);
                    if (naturalTop != Integer.MIN_VALUE && naturalTop >= target) {
                        continue;
                    }
                    int from = naturalTop == Integer.MIN_VALUE ? target - com.hycolonies.core.building.TerrainFillPlan.MAX_DEPTH + 1 : naturalTop + 1;
                    if (target - from > com.hycolonies.core.building.TerrainFillPlan.MAX_DEPTH) {
                        from = target - com.hycolonies.core.building.TerrainFillPlan.MAX_DEPTH + 1;
                    }
                    boolean wrote = false;
                    for (int y = from; y <= target; y++) {
                        String id = readBlockId(chunkStore, x, y, z);
                        if (!isOpenForFoundation(id) && !com.hycolonies.core.building.VegetationClearing.isPlantOrLeaves(id)) {
                            continue;
                        }
                        if (hasFluid(world, x, y, z)) {
                            clearFluid(chunkStore, x, y, z);
                        }
                        String placeId = y == target ? surface : "Soil_Dirt";
                        if (placeBlockId(chunkStore, placeId, x, y, z)) {
                            placed++;
                            wrote = true;
                        }
                    }
                    if (wrote) {
                        any = true;
                        embankmentColumns.add(prefix + x + "," + z + "," + target);
                    }
                }
            }
            if (!any && ring > margin) {
                break;
            }
        }
        return placed;
    }

    private boolean outerRingsBlocked(World world, ColonyBuilding building, FootprintBox box, int baseY) {
        int blocked = 0;
        int total = 0;
        for (int ring = 2; ring <= 3; ring++) {
            for (int z = box.minZ() - ring; z <= box.maxZ() + ring; z++) {
                for (int x = box.minX() - ring; x <= box.maxX() + ring; x++) {
                    if (com.hycolonies.core.building.TerrainFillPlan.ringOf(box, x, z) != ring) {
                        continue;
                    }
                    total++;
                    if (blockedForEmbankment(world, building, x, z, baseY, baseY)) {
                        blocked++;
                    }
                }
            }
        }
        return total > 0 && blocked * 3 >= total;
    }

    private boolean blockedForEmbankment(World world, ColonyBuilding building, int x, int z, int baseY, int target) {
        return blockedForEmbankment(world, building, x, z, baseY, target, 2);
    }

    private boolean blockedForEmbankment(World world, ColonyBuilding building, int x, int z, int baseY, int target, int ring) {
        if (insideOtherBuilding(building, x, z)) {
            return true;
        }
        // Ring 1 always covers the foundation face, even in deep water.
        // Shallow water (column up to 3) is drained and filled on every ring.
        int depth = waterColumnDepth(world, x, z, baseY);
        if (!com.hycolonies.core.building.TerrainFillPlan.skipWater(ring, depth)) {
            // water is allowed here
        } else {
            return true;
        }
        ChunkStore chunkStore = world.getChunkStore();
        for (int y = target; y >= target - 1; y--) {
            String id = readBlockId(chunkStore, x, y, z);
            if (isPlayerBuilt(id)) {
                return true;
            }
        }
        return false;
    }

    private boolean insideOtherBuilding(ColonyBuilding self, int x, int z) {
        if (colonyRegistry == null) {
            return false;
        }
        for (ColonySite site : colonyRegistry.getSites()) {
            if (site == null) {
                continue;
            }
            for (ColonyBuilding b : site.getBuildings()) {
                if (b == null || b == self || (self.getId() != null && self.getId().equals(b.getId()))) {
                    continue;
                }
                if (b.getFootprint().containsXZ(x, z)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Consecutive fluid cells in the column, counted from the floor downward. */
    private int waterColumnDepth(World world, int x, int z, int baseY) {
        int depth = 0;
        boolean seen = false;
        for (int y = baseY; y >= baseY - com.hycolonies.core.building.TerrainFillPlan.MAX_DEPTH; y--) {
            if (hasFluid(world, x, y, z)) {
                seen = true;
                depth++;
            } else if (seen) {
                break;
            }
        }
        return depth;
    }

    private static boolean isPlayerBuilt(String id) {
        if (id == null || isOpenForFoundation(id)) {
            return false;
        }
        String low = id.toLowerCase(java.util.Locale.ROOT);
        if (low.startsWith("soil_") || low.startsWith("rock_") || low.startsWith("sand_") || low.contains("grass")
                || low.startsWith("plant_") || low.contains("snow") || low.contains("gravel")) {
            return false;
        }
        return true;
    }

    private int naturalTop(ChunkStore chunkStore, int x, int z, int baseY) {
        for (int y = baseY + 2; y >= baseY - com.hycolonies.core.building.TerrainFillPlan.MAX_DEPTH; y--) {
            String id = readBlockId(chunkStore, x, y, z);
            if (!isOpenForFoundation(id) && !com.hycolonies.core.building.VegetationClearing.isVegetation(id)
                    && !com.hycolonies.core.building.VegetationClearing.isPlantOrLeaves(id)) {
                return y;
            }
        }
        return Integer.MIN_VALUE;
    }

    private String sampleBiomeSurface(ChunkStore chunkStore, FootprintBox box, int baseY) {
        java.util.Map<String, Integer> grass = new java.util.HashMap<>();
        String firstNatural = null;
        int outer = com.hycolonies.core.building.TerrainFillPlan.MAX_RINGS + 3;
        for (int ring = com.hycolonies.core.building.TerrainFillPlan.MAX_RINGS + 1; ring <= outer; ring++) {
            for (int z = box.minZ() - ring; z <= box.maxZ() + ring; z++) {
                for (int x = box.minX() - ring; x <= box.maxX() + ring; x++) {
                    if (com.hycolonies.core.building.TerrainFillPlan.ringOf(box, x, z) != ring) {
                        continue;
                    }
                    int top = naturalTop(chunkStore, x, z, baseY);
                    if (top == Integer.MIN_VALUE) {
                        continue;
                    }
                    String id = readBlockId(chunkStore, x, top, z);
                    if (id == null || isOpenForFoundation(id) || isPlayerBuilt(id)) {
                        continue;
                    }
                    if (firstNatural == null) {
                        firstNatural = id;
                    }
                    if (id.startsWith("Soil_Grass")) {
                        grass.merge(id, 1, Integer::sum);
                    }
                }
            }
        }
        String best = null;
        int bestCount = 0;
        for (var e : grass.entrySet()) {
            if (e.getValue() > bestCount) {
                best = e.getKey();
                bestCount = e.getValue();
            }
        }
        if (best != null) {
            return best;
        }
        return com.hycolonies.core.building.TerrainFillPlan.surfaceBlock(firstNatural);
    }

    private boolean placeBlockId(ChunkStore chunkStore, String id, int x, int y, int z) {
        try {
            BlockTypeAssetMap<String, BlockType> assetMap = BlockType.getAssetMap();
            if (assetMap == null || id == null) {
                return false;
            }
            int index = assetMap.getIndex(id);
            BlockType type = assetMap.getAsset(id);
            if (index < 0 || type == null) {
                return false;
            }
            Ref<ChunkStore> sectionRef = chunkStore.getChunkSectionReferenceAtBlock(x, y, z);
            if (sectionRef == null || !sectionRef.isValid()) {
                return false;
            }
            return BlockOperations.setBlock(chunkStore, sectionRef, x, y, z, index, type, 0, 0, 0);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private boolean embankmentSupports(ColonyBuilding building, int x, int z, int stepY) {
        String prefix = building.getId() + ":" + x + "," + z + ",";
        for (String k : embankmentColumns) {
            if (k.startsWith(prefix)) {
                int top = Integer.parseInt(k.substring(prefix.length()));
                if (top >= stepY) {
                    return true;
                }
            }
        }
        return false;
    }

    private int buildEntranceSteps(World world, ChunkStore chunkStore, Map<BlockMaterial, ResolvedBlock> palette,
                                   ColonyBuilding building, BuildingBlueprint blueprint, int level, int baseY) {
        int[] local = com.hycolonies.core.movement.BuildingEntrances.localDoor(blueprint, level);
        if (local == null) {
            return 0;
        }
        int[] outside = transformDoorOutside(local, building.getRotationSteps(), building.isMirrored());
        int ox = outside[2];
        int oz = outside[3];
        if (ox == 0 && oz == 0) {
            return 0;
        }
        int doorX = building.getAnchorX() + outside[0];
        int doorZ = building.getAnchorZ() + outside[1];
        // Walk outward from the cell just outside the door until the ground reaches the floor level.
        int placed = 0;
        BlockFacing climb = facingOf(-ox, -oz);
        int rotation = BlockFacing.nativeStairRotationIndex(climb);
        int[] ground = new int[FOUNDATION_MAX_DEPTH];
        for (int step = 1; step <= FOUNDATION_MAX_DEPTH; step++) {
            int x = doorX + ox * step;
            int z = doorZ + oz * step;
            int groundTop = Integer.MIN_VALUE;
            for (int y = baseY; y >= baseY - FOUNDATION_MAX_DEPTH - 1; y--) {
                if (!isOpenForFoundation(readBlockId(chunkStore, x, y, z))) {
                    groundTop = y;
                    break;
                }
            }
            ground[step - 1] = groundTop;
        }
        for (com.hycolonies.core.building.FoundationPlan.Step st : com.hycolonies.core.building.FoundationPlan.entranceSteps(baseY, ground)) {
            int step = st.outward();
            int stepY = st.y();
            int x = doorX + ox * step;
            int z = doorZ + oz * step;
            if (!com.hycolonies.core.building.TerrainFillPlan.needsEntranceStep(embankmentSupports(building, x, z, stepY))) {
                continue;
            }
            int groundTop = ground[step - 1];
            if (isOpenForFoundation(readBlockId(chunkStore, x, stepY, z))) {
                if (placeResolved(chunkStore, palette, BlockMaterial.STAIRS_STONE, x, stepY, z, rotation)) {
                    placed++;
                }
            }
            for (int y : com.hycolonies.core.building.FoundationPlan.fillYs(stepY, groundTop)) {
                if (isOpenForFoundation(readBlockId(chunkStore, x, y, z))) {
                    placeResolved(chunkStore, palette, BlockMaterial.STONE_FLOOR, x, y, z, 0);
                }
            }
        }
        return placed;
    }

    private static BlockFacing facingOf(int dx, int dz) {
        if (dz < 0) return BlockFacing.NORTH;
        if (dz > 0) return BlockFacing.SOUTH;
        if (dx > 0) return BlockFacing.EAST;
        if (dx < 0) return BlockFacing.WEST;
        return BlockFacing.NORTH;
    }

    /** {outsideX, outsideZ, outDx, outDz} in world-relative offsets, door transformed with the building. */
    private static int[] transformDoorOutside(int[] local, int rotationSteps, boolean mirrored) {
        int dx = mirrored ? -local[0] : local[0];
        int dz = local[1];
        int ox = mirrored ? -local[2] : local[2];
        int oz = local[3];
        int rot = Math.floorMod(rotationSteps, 4);
        for (int i = 0; i < rot; i++) {
            int ndx = -dz; dz = dx; dx = ndx;
            int nox = -oz; oz = ox; ox = nox;
        }
        return new int[]{dx, dz, ox, oz};
    }

    /**
     * Places a single blueprint block on the live {@link World} thread (used by the physical Builder).
     */
    public boolean placeSingleBlueprintBlock(World world, int bx, int by, int bz, BlueprintMaterial material) {
        return placeSingleBlueprintBlock(world, bx, by, bz, material, null);
    }

    /**
     * Places a single blueprint block with an optional slope {@code facing} (already transformed with the
     * building rotation/mirror). The facing becomes the native block rotation index; see
     * {@link com.hycolonies.core.building.BlockFacing#nativeRoofRotationIndex(BlockFacing)}.
     */
    public boolean placeSingleBlueprintBlock(World world, int bx, int by, int bz, BlueprintMaterial material,
                                             BlockFacing facing) {
        if (world == null || material == null) {
            return false;
        }
        Map<BlockMaterial, ResolvedBlock> palette = resolvePalette();
        ResolvedBlock resolved = palette.get(mapBlueprintMaterial(material));
        if (resolved == null) {
            return false;
        }
        int placeIndex = resolved.index();
        BlockType placeType = resolved.blockType();
        if (material == BlueprintMaterial.BANNER) {
            var banner = com.hycolonies.hytale.flag.ColonyBannerBlocks.resolveFor(bx, bz);
            if (banner != null) {
                placeIndex = banner.index();
                placeType = banner.blockType();
            }
        }
        ChunkStore chunkStore = world.getChunkStore();
        Ref<ChunkStore> sectionRef = chunkStore.getChunkSectionReferenceAtBlock(bx, by, bz);
        if (sectionRef == null || !sectionRef.isValid()) {
            return false;
        }
        boolean ok = BlockOperations.setBlock(
                chunkStore, sectionRef, bx, by, bz,
                placeIndex, placeType, nativeRotationIndex(material, facing), 0, placementSettings(material)
        );
        if (ok && RoofPieceFootprint.isRoof(material)) {
            refreshConnectedRoof(chunkStore, sectionRef, bx, by, bz, resolved.index(),
                    BlockFacing.nativeRoofRotationIndex(facing));
        }
        if (ok && material != BlueprintMaterial.AIR) {
            try {
                BlockOperations.spawnBlockParticles(chunkStore, bx, by, bz, resolved.index(), 0, false);
            } catch (RuntimeException ignored) {
                // Visual particles are best-effort
            }
        }
        return ok;
    }

    /**
     * Runs the same native connected-block pass the player placement interaction runs after
     * {@code setBlock}: {@link ConnectedBlocksUtil#setConnectedBlockAndNotifyNeighbors}. Roof pieces use the
     * ConnectedBlockRuleSet "Roof", so corners, inverted corners, toppers and hollow variants are resolved
     * for the placed piece and its roof neighbours (3x3x3, depth 3). Plain {@code setBlock} never does this.
     * Multi-cell pieces also get their filler cells written by {@code setBlock} itself (settings 0).
     */
    static void refreshConnectedRoof(ChunkStore chunkStore, Ref<ChunkStore> sectionRef, int bx, int by, int bz,
                                     int blockIndex, int rotationIndex) {
        try {
            BlockSection blockSection = chunkStore.getStore().getComponent(sectionRef, BlockSection.getComponentType());
            if (blockSection == null) {
                return;
            }
            ConnectedBlocksUtil.setConnectedBlockAndNotifyNeighbors(
                    chunkStore,
                    blockIndex,
                    RotationTuple.get(rotationIndex),
                    UP_NORMAL,
                    new Vector3i(bx, by, bz),
                    sectionRef,
                    blockSection
            );
        } catch (RuntimeException e) {
            // Connected shapes are cosmetic; never fail the placement because of them
        }
    }

    private static final Vector3i UP_NORMAL = new Vector3i(0, 1, 0);

    /**
     * Breaks a single block at (bx, by, bz) on the live {@link World} thread, spawning break particles.
     */
    public boolean breakSingleBlock(World world, int bx, int by, int bz) {
        if (world == null) {
            return false;
        }
        ChunkStore chunkStore = world.getChunkStore();
        Ref<ChunkStore> sectionRef = chunkStore.getChunkSectionReferenceAtBlock(bx, by, bz);
        if (sectionRef == null || !sectionRef.isValid()) {
            return false;
        }
        int prevId = BlockType.EMPTY_ID;
        try {
            BlockSection sec = chunkStore.getStore().getComponent(sectionRef, BlockSection.getComponentType());
            if (sec != null) {
                prevId = sec.get(bx & ChunkUtil.SIZE_MASK, by & ChunkUtil.SIZE_MASK, bz & ChunkUtil.SIZE_MASK);
            }
        } catch (RuntimeException ignored) {
            // ignore
        }
        boolean ok = BlockOperations.setBlock(
                chunkStore, sectionRef, bx, by, bz,
                BlockType.EMPTY_ID, BlockType.EMPTY, 0, 0, 0
        );
        if (ok) {
            // Let neighbouring roof pieces drop corner/topper states that depended on the removed block
            refreshConnectedRoof(chunkStore, sectionRef, bx, by, bz, BlockType.EMPTY_ID, 0);
        }
        if (ok && prevId > 0 && prevId != BlockType.EMPTY_ID) {
            try {
                BlockOperations.spawnBlockParticles(chunkStore, bx, by, bz, prevId, 0, true);
            } catch (RuntimeException ignored) {
                // Visual particles are best-effort
            }
        }
        return ok;
    }

    /**
     * Resolves the drop/item ID for a Hytale block ID, falling back cleanly to {@code blockId}.
     */
    public static String resolveBlockItemId(String blockId) {
        if (blockId == null || blockId.isBlank()) {
            return blockId;
        }
        try {
            BlockTypeAssetMap<String, BlockType> assetMap = BlockType.getAssetMap();
            if (assetMap != null) {
                BlockType bt = assetMap.getAsset(blockId);
                if (bt != null && bt.getItem() != null && bt.getItem().getId() != null) {
                    return bt.getItem().getId();
                }
            }
        } catch (RuntimeException ignored) {
            // Fallback to raw blockId
        }
        return blockId;
    }

    private static BlockMaterial mapBlueprintMaterial(BlueprintMaterial mat) {
        if (mat == null) {
            return BlockMaterial.AIR;
        }
        return switch (mat) {
            case AIR -> BlockMaterial.AIR;
            case STONE_FLOOR -> BlockMaterial.STONE_FLOOR;
            case PATH -> BlockMaterial.PATH;
            case STONE_WALL -> BlockMaterial.STONE_WALL;
            case WOOD_PLANK -> BlockMaterial.WOOD_PLANK;
            case WOOD_LOG -> BlockMaterial.WOOD_LOG;
            case ROOF -> BlockMaterial.ROOF;
            case ROOF_STEEP -> BlockMaterial.ROOF_STEEP;
            case ROOF_SHALLOW -> BlockMaterial.ROOF_SHALLOW;
            case ROOF_FLAT -> BlockMaterial.ROOF_FLAT;
            case FENCE -> BlockMaterial.FENCE;
            case LANTERN -> BlockMaterial.LANTERN;
            case CRATE -> BlockMaterial.CRATE;
            case CHEST -> BlockMaterial.CHEST;
            case CAMPFIRE -> BlockMaterial.CAMPFIRE;
            case FARMLAND -> BlockMaterial.FARMLAND;
            case ORE_BLOCK -> BlockMaterial.ORE_BLOCK;
            case GLASS -> BlockMaterial.GLASS;
            case ROOF_SLATE -> BlockMaterial.ROOF_SLATE;
            case ROOF_SLATE_STEEP -> BlockMaterial.ROOF_SLATE_STEEP;
            case ROOF_SLATE_SHALLOW -> BlockMaterial.ROOF_SLATE_SHALLOW;
            case ROOF_SLATE_FLAT -> BlockMaterial.ROOF_SLATE_FLAT;
            case HAY_BALE -> BlockMaterial.HAY_BALE;
            case FLOWER_BED -> BlockMaterial.FLOWER_BED;
            case LEAVES -> BlockMaterial.LEAVES;
            case BANNER -> BlockMaterial.BANNER;
            case PLASTER -> BlockMaterial.PLASTER;
            case DOOR -> BlockMaterial.DOOR;
            case BED_CRUDE -> BlockMaterial.BED_CRUDE;
            case BED -> BlockMaterial.BED;
            case TABLE -> BlockMaterial.TABLE;
            case CHAIR -> BlockMaterial.CHAIR;
            case STOOL -> BlockMaterial.STOOL;
            case SHELF -> BlockMaterial.SHELF;
            case BOOKCASE -> BlockMaterial.BOOKCASE;
            case BARREL -> BlockMaterial.BARREL;
            case WARDROBE -> BlockMaterial.WARDROBE;
            case BUILDER_BENCH -> BlockMaterial.BUILDER_BENCH;
            case WORKBENCH -> BlockMaterial.WORKBENCH;
            case SAW_BENCH -> BlockMaterial.SAW_BENCH;
            case FARM_BENCH -> BlockMaterial.FARM_BENCH;
            case MAP -> BlockMaterial.MAP;
            case RUG -> BlockMaterial.RUG;
            case CANDLE -> BlockMaterial.CANDLE;
            case PLANTER -> BlockMaterial.PLANTER;
            case STAIRS_STONE -> BlockMaterial.STAIRS_STONE;
            case STAIRS_WOOD -> BlockMaterial.STAIRS_WOOD;
            case SLAB_STONE -> BlockMaterial.SLAB_STONE;
            case SIGN -> BlockMaterial.SIGN;
            case PLASTER_TIMBER -> BlockMaterial.PLASTER_TIMBER;
            case WOOD_BEAM -> BlockMaterial.WOOD_BEAM;
            case WOOD_BRANCH -> BlockMaterial.WOOD_BRANCH;
            case WOOD_HALF -> BlockMaterial.WOOD_HALF;
            case ROOF_HOLLOW -> BlockMaterial.ROOF_HOLLOW;
            case STONE_WALL_THIN -> BlockMaterial.STONE_WALL_THIN;
            case STONE_BRICK_MOSSY -> BlockMaterial.STONE_BRICK_MOSSY;
            case STONE_COBBLE_MOSSY -> BlockMaterial.STONE_COBBLE_MOSSY;
            case VINE_WALL -> BlockMaterial.VINE_WALL;
            case VINE_HANG -> BlockMaterial.VINE_HANG;
            case MOSS_RUG -> BlockMaterial.MOSS_RUG;
            case BUSH -> BlockMaterial.BUSH;
            case FERN -> BlockMaterial.FERN;
            case GRASS_TALL -> BlockMaterial.GRASS_TALL;
            case WALL_LANTERN -> BlockMaterial.WALL_LANTERN;
            case WINDOW_TAVERN -> BlockMaterial.WINDOW_TAVERN;
            case ROOF_REDWOOD -> BlockMaterial.ROOF_REDWOOD;
            case ROOF_REDWOOD_STEEP -> BlockMaterial.ROOF_REDWOOD_STEEP;
            case ROOF_REDWOOD_HOLLOW -> BlockMaterial.ROOF_REDWOOD_HOLLOW;
            case BEAM_GOLDENWOOD -> BlockMaterial.BEAM_GOLDENWOOD;
            case FENCE_GOLDENWOOD -> BlockMaterial.FENCE_GOLDENWOOD;
            case PILLAR_STONE_BASE -> BlockMaterial.PILLAR_STONE_BASE;
            case PILLAR_STONE_MIDDLE -> BlockMaterial.PILLAR_STONE_MIDDLE;
            case STONE_BRICK_WALL -> BlockMaterial.STONE_BRICK_WALL;
            case SANDSTONE_RED_WALL -> BlockMaterial.SANDSTONE_RED_WALL;
            case RUNIC_TEAL_BRICK -> BlockMaterial.RUNIC_TEAL_BRICK;
            case RUNIC_TEAL_HALF -> BlockMaterial.RUNIC_TEAL_HALF;
            case STAIRS_RUNIC_TEAL -> BlockMaterial.STAIRS_RUNIC_TEAL;
            case LANTERN_CEILING -> BlockMaterial.LANTERN_CEILING;
            case IRON_BARS -> BlockMaterial.IRON_BARS;
            case FLOWER_RED -> BlockMaterial.FLOWER_RED;
            case FLOWER_BLUE -> BlockMaterial.FLOWER_BLUE;
            case FLOWER_YELLOW -> BlockMaterial.FLOWER_YELLOW;
            case GRAVEL -> BlockMaterial.GRAVEL;
            case GRAVEL_MOSSY -> BlockMaterial.GRAVEL_MOSSY;
            case COUNTER -> BlockMaterial.COUNTER;
            case TAVERN_BENCH -> BlockMaterial.TAVERN_BENCH;
            case MUG -> BlockMaterial.MUG;
        };
    }

    /** Resolves terrain surface height at (x, z) only when the chunk is loaded; returns null otherwise. */
    public static Integer resolveSurfaceYIfLoaded(World world, int x, int z) {
        if (world == null) {
            return null;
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
            // Chunk not resident
        }
        return null;
    }

    /**
     * Resolves and locks a colony site's ground anchor Y once. Never re-derives surface Y
     * after the site has been anchored/built so materialization stays idempotent.
     */
    public static int resolveSiteAnchorYOnce(World world, ColonySite site) {
        if (site == null) {
            return 64;
        }
        if (site.hasAnchoredY()) {
            return site.getY();
        }
        Integer loaded = resolveSurfaceYIfLoaded(world, site.getX(), site.getZ());
        if (loaded != null) {
            site.setY(loaded);
            site.setYAnchored(true);
            return loaded;
        }
        return site.getY();
    }

    /**
     * Resolves and locks a building's ground anchor Y once. Never re-derives surface Y
     * after the building has been anchored or built so upgrades never stack on top of roofs.
     */
    public static int resolveBuildingAnchorYOnce(World world, ColonyBuilding building) {
        if (building == null) {
            return 64;
        }
        if (building.hasResolvedAnchorY()) {
            return building.getAnchorY();
        }
        Integer loaded = resolveSurfaceYIfLoaded(world, building.getAnchorX(), building.getAnchorZ());
        if (loaded != null) {
            building.setAnchorY(loaded);
            building.setAnchorYResolved(true);
            return loaded;
        }
        return building.getAnchorY();
    }

    /**
     * Resolves a safe ground-level standing Y (feet block) for colonists and players at (x, z),
     * avoiding roofs, leaves, and elevated blocks.
     */
    public static int resolveWalkableGroundY(World world, ColonySite site, int x, int z, int referenceY) {
        return com.hycolonies.core.movement.ColonistGroundResolver.resolveWalkableY(
                createWorldBlockReader(world), site, x, z, referenceY);
    }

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
            NativeBlockPalette.Entry entry = NativeBlockPalette.entry(material.name());
            if (entry == null) {
                warnOnce(material, "[HyColonies] No native block mapping for material " + material + "; block skipped.");
                continue;
            }
            ResolvedBlock found = findFirstValidBlock(assetMap, entry.resolutionOrder());
            if (found == null) {
                // Safe default of the material class (itself a verified vanilla id), never a keyword guess.
                found = findFirstValidBlock(assetMap, new String[]{entry.safeDefault(), "Rock_Stone"});
            }
            if (found == null) {
                warnOnce(material, "[HyColonies] Could not resolve any native block for material " + material
                        + " (tried " + entry.resolutionOrder() + "); block skipped.");
                continue;
            }
            if (!found.blockType().getId().equals(entry.primary())) {
                warnOnce(material, "[HyColonies] Native block '" + entry.primary() + "' for material " + material
                        + " is unavailable; using '" + found.blockType().getId() + "' instead.");
            }
            resolved.put(material, found);
        }
        return resolved;
    }

    private static final java.util.Set<BlockMaterial> WARNED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private static void warnOnce(BlockMaterial material, String message) {
        if (WARNED.add(material)) {
            java.util.logging.Logger.getLogger("HyColonies").warning(message);
        }
    }

    private ResolvedBlock findFirstValidBlock(BlockTypeAssetMap<String, BlockType> assetMap, List<String> candidates) {
        return candidates == null ? null : findFirstValidBlock(assetMap, candidates.toArray(new String[0]));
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
                boolean border = (Math.abs(dx) == half || Math.abs(dz) == half);
                out.add(new BlockPlacement(dx, 5, dz, BlockMaterial.ROOF));
                if (!border) {
                    out.add(new BlockPlacement(dx, 6, dz, BlockMaterial.ROOF));
                }
            }
        }
        // Interior lanterns & banner
        out.add(new BlockPlacement(-2, 1, -2, BlockMaterial.LANTERN));
        out.add(new BlockPlacement(2, 1, -2, BlockMaterial.LANTERN));
        out.add(new BlockPlacement(0, 1, -3, BlockMaterial.BANNER));
    }

    private void appendSpecializationWorkshop(List<BlockPlacement> out, ColonySpecialization spec) {
        int ox = 8;
        int oz = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean border = (Math.abs(dx) == 2 || Math.abs(dz) == 2);
                BlockMaterial floor = (spec == ColonySpecialization.FARMING && !border)
                        ? BlockMaterial.FARMLAND : BlockMaterial.STONE_FLOOR;
                out.add(new BlockPlacement(ox + dx, 0, oz + dz, floor));
            }
        }
        if (spec == ColonySpecialization.MINING) {
            out.add(new BlockPlacement(ox, 1, oz, BlockMaterial.ORE_BLOCK));
            out.add(new BlockPlacement(ox + 1, 1, oz, BlockMaterial.ORE_BLOCK));
        } else if (spec == ColonySpecialization.SMITHING) {
            out.add(new BlockPlacement(ox, 1, oz, BlockMaterial.FORGE));
        } else if (spec == ColonySpecialization.LOGGING) {
            out.add(new BlockPlacement(ox, 1, oz, BlockMaterial.WOOD_LOG));
            out.add(new BlockPlacement(ox + 1, 1, oz, BlockMaterial.WOOD_LOG));
        } else {
            out.add(new BlockPlacement(ox, 1, oz, BlockMaterial.CRATE));
        }
        out.add(new BlockPlacement(ox - 2, 1, oz + 2, BlockMaterial.LANTERN));
    }

    private void appendWarehouse(List<BlockPlacement> out) {
        int ox = -8;
        int oz = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                out.add(new BlockPlacement(ox + dx, 0, oz + dz, BlockMaterial.STONE_FLOOR));
                boolean border = (Math.abs(dx) == 2 || Math.abs(dz) == 2);
                if (border && !(dz == 2 && dx == 0)) {
                    out.add(new BlockPlacement(ox + dx, 1, oz + dz, BlockMaterial.WOOD_PLANK));
                    out.add(new BlockPlacement(ox + dx, 2, oz + dz, BlockMaterial.WOOD_PLANK));
                }
                out.add(new BlockPlacement(ox + dx, 3, oz + dz, BlockMaterial.ROOF));
            }
        }
        out.add(new BlockPlacement(ox - 1, 1, oz - 1, BlockMaterial.CHEST));
        out.add(new BlockPlacement(ox + 1, 1, oz - 1, BlockMaterial.CHEST));
        out.add(new BlockPlacement(ox, 1, oz, BlockMaterial.CRATE));
    }

    private void appendThrivingDefensesAndCottages(List<BlockPlacement> out) {
        int ox = 0;
        int oz = -9;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                out.add(new BlockPlacement(ox + dx, 0, oz + dz, BlockMaterial.STONE_FLOOR));
                boolean border = (Math.abs(dx) == 2 || Math.abs(dz) == 2);
                if (border) {
                    out.add(new BlockPlacement(ox + dx, 1, oz + dz, BlockMaterial.FENCE));
                }
            }
        }
        out.add(new BlockPlacement(ox, 1, oz, BlockMaterial.LANTERN));
        out.add(new BlockPlacement(ox + 2, 2, oz + 2, BlockMaterial.BANNER));
    }
}
