package com.hycolonies.core.building;

import com.hycolonies.core.Commodity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable hand-designed blueprint variant loaded from JSON data resources.
 * All levels (1..4) live inside the same reserved level-4 footprint.
 */
public final class BuildingBlueprint {

    public record LevelBlueprint(
            int level,
            Map<Commodity, Integer> materials,
            List<BlueprintBlock> localBlocks
    ) {
        public LevelBlueprint {
            materials = Collections.unmodifiableMap(new EnumMap<>(materials));
            localBlocks = List.copyOf(localBlocks);
        }
    }

    private final BuildingType buildingType;
    private final String variantId;
    private final String displayName;
    private final int footprintWidth;
    private final int footprintDepth;
    private final int maxHeight;
    private final Map<Integer, LevelBlueprint> levels;

    public BuildingBlueprint(
            BuildingType buildingType,
            String variantId,
            String displayName,
            int footprintWidth,
            int footprintDepth,
            int maxHeight,
            Map<Integer, LevelBlueprint> levels
    ) {
        this.buildingType = Objects.requireNonNull(buildingType, "buildingType");
        this.variantId = Objects.requireNonNull(variantId, "variantId");
        this.displayName = displayName != null ? displayName : variantId;
        this.footprintWidth = footprintWidth;
        this.footprintDepth = footprintDepth;
        this.maxHeight = maxHeight;
        this.levels = Collections.unmodifiableMap(new LinkedHashMap<>(levels));
    }

    public BuildingType getBuildingType() {
        return buildingType;
    }

    public String getVariantId() {
        return variantId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getFootprintWidth() {
        return footprintWidth;
    }

    public int getFootprintDepth() {
        return footprintDepth;
    }

    public int getMaxHeight() {
        return maxHeight;
    }

    public LevelBlueprint getLevel(int level) {
        return levels.get(level);
    }

    public Map<Integer, LevelBlueprint> getLevels() {
        return levels;
    }

    public Map<Commodity, Integer> getMaterialsForLevel(int level) {
        LevelBlueprint lb = levels.get(level);
        return lb != null ? lb.materials() : Map.of();
    }

    /**
     * Computes the world-space reserved max-level footprint box centered on (anchorX, anchorY, anchorZ).
     */
    public FootprintBox footprintBounds(int anchorX, int anchorY, int anchorZ, int rotationSteps) {
        int rot = Math.floorMod(rotationSteps, 4);
        int w = (rot % 2 == 0) ? footprintWidth : footprintDepth;
        int d = (rot % 2 == 0) ? footprintDepth : footprintWidth;
        int halfW = w / 2;
        int halfD = d / 2;
        return new FootprintBox(
                anchorX - halfW,
                anchorX - halfW + w - 1,
                anchorY,
                anchorY + Math.max(1, maxHeight) - 1,
                anchorZ - halfD,
                anchorZ - halfD + d - 1
        );
    }

    /**
     * Returns all non-AIR blocks for {@code level}, transformed by horizontal mirror (optional)
     * and 90-degree clockwise rotation steps (0..3).
     */
    public List<BlueprintBlock> transformedBlocks(int level, int rotationSteps, boolean mirrored) {
        LevelBlueprint lb = levels.get(level);
        if (lb == null) {
            return List.of();
        }
        int rot = Math.floorMod(rotationSteps, 4);
        List<BlueprintBlock> out = new ArrayList<>(lb.localBlocks().size());
        for (BlueprintBlock b : lb.localBlocks()) {
            if (b.material() == BlueprintMaterial.AIR) {
                continue;
            }
            int x = mirrored ? -b.dx() : b.dx();
            int z = b.dz();
            int rx;
            int rz;
            switch (rot) {
                case 1 -> { rx = -z; rz = x; }
                case 2 -> { rx = -x; rz = -z; }
                case 3 -> { rx = z; rz = -x; }
                default -> { rx = x; rz = z; }
            }
            BlockFacing facing = b.facing() == null ? null : b.facing().transform(rot, mirrored);
            out.add(new BlueprintBlock(rx, b.dy(), rz, b.material(), b.stage(), facing));
        }
        return out;
    }

    /**
     * Returns transformed blocks filtered to a specific {@link BuildStage}.
     */
    public List<BlueprintBlock> transformedBlocksForStage(int level, int rotationSteps, boolean mirrored, BuildStage stage) {
        List<BlueprintBlock> all = transformedBlocks(level, rotationSteps, mirrored);
        List<BlueprintBlock> filtered = new ArrayList<>();
        for (BlueprintBlock b : all) {
            if (b.stage() == stage) {
                filtered.add(b);
            }
        }
        return filtered;
    }
}
