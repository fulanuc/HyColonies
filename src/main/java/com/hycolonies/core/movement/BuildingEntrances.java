package com.hycolonies.core.movement;

import com.hycolonies.core.building.BlueprintBlock;
import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.FootprintBox;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Finds the door/entrance of a building from its blueprint: a floor cell at dy = 1 that has no wall
 * block but is enclosed by walls on the row/column, on the outer edge of the floor. The entrance
 * point returned is the cell just outside that door, where road routes end.
 */
public final class BuildingEntrances {

    private BuildingEntrances() {
    }

    /** World position {x, standY, z} just outside the building door, or the anchor if unknown. */
    public static int[] entranceOutside(ColonyBuilding building) {
        if (building == null) {
            return null;
        }
        BlueprintRegistry reg = BlueprintRegistry.getInstance();
        BuildingBlueprint bp = reg.getBlueprint(building.getType(), building.getVariantId())
                .orElse(reg.getDefault(building.getType()));
        int level = Math.max(1, building.getLevel() > 0 ? building.getLevel() : building.getTargetLevel());
        int[] local = bp == null ? null : localDoor(bp, level);
        if (local == null) {
            return new int[]{building.getAnchorX(), building.getAnchorY() + 1, building.getAnchorZ()};
        }
        int[] outside = transform(local[0], local[1], local[2], local[3], building.getRotationSteps(), building.isMirrored());
        return new int[]{building.getAnchorX() + outside[0], building.getAnchorY() + 1, building.getAnchorZ() + outside[1]};
    }

    /** World position {x, standY, z} one cell inside the door, or null when no door is known. */
    public static int[] entranceInside(ColonyBuilding building) {
        if (building == null) return null;
        BlueprintRegistry reg = BlueprintRegistry.getInstance();
        BuildingBlueprint bp = reg.getBlueprint(building.getType(), building.getVariantId())
                .orElse(reg.getDefault(building.getType()));
        int level = Math.max(1, building.getLevel() > 0 ? building.getLevel() : building.getTargetLevel());
        int[] local = bp == null ? null : localDoor(bp, level);
        if (local == null) return null;
        int[] inside = transform(local[0], local[1], -local[2], -local[3], building.getRotationSteps(), building.isMirrored());
        return new int[]{building.getAnchorX() + inside[0], building.getAnchorY() + 1, building.getAnchorZ() + inside[1]};
    }

    /**
     * Returns {dx, dz, outDx, outDz} of the door cell in untransformed local coordinates, or null.
     */
    public static int[] localDoor(BuildingBlueprint bp, int level) {
        List<BlueprintBlock> blocks = bp.transformedBlocks(level, 0, false);
        if (blocks.isEmpty() && level != 1) {
            blocks = bp.transformedBlocks(1, 0, false);
        }
        Set<Long> floor = new HashSet<>();
        Set<Long> walls = new HashSet<>();
        for (BlueprintBlock b : blocks) {
            if (b.dy() == 0 && b.material() != BlueprintMaterial.AIR) {
                floor.add(key(b.dx(), b.dz()));
            } else if (b.dy() == 1 && isWallLike(b.material())) {
                walls.add(key(b.dx(), b.dz()));
            }
        }
        if (floor.isEmpty()) {
            return null;
        }
        int bestScore = Integer.MIN_VALUE;
        int[] best = null;
        for (long k : floor) {
            int dx = (int) (k >> 32);
            int dz = (int) k;
            if (walls.contains(k)) {
                continue;
            }
            // door: wall neighbours on two opposite sides (gap in a wall line)
            boolean gapX = walls.contains(key(dx - 1, dz)) && walls.contains(key(dx + 1, dz));
            boolean gapZ = walls.contains(key(dx, dz - 1)) && walls.contains(key(dx, dz + 1));
            // Double door: two openings side by side, walls just outside the pair.
            boolean dblX = !gapX && (
                    (!walls.contains(key(dx + 1, dz)) && floor.contains(key(dx + 1, dz))
                            && walls.contains(key(dx - 1, dz)) && walls.contains(key(dx + 2, dz)))
                    || (!walls.contains(key(dx - 1, dz)) && floor.contains(key(dx - 1, dz))
                            && walls.contains(key(dx + 1, dz)) && walls.contains(key(dx - 2, dz))));
            boolean dblZ = !gapZ && (
                    (!walls.contains(key(dx, dz + 1)) && floor.contains(key(dx, dz + 1))
                            && walls.contains(key(dx, dz - 1)) && walls.contains(key(dx, dz + 2)))
                    || (!walls.contains(key(dx, dz - 1)) && floor.contains(key(dx, dz - 1))
                            && walls.contains(key(dx, dz + 1)) && walls.contains(key(dx, dz - 2))));
            if (!gapX && !gapZ && !dblX && !dblZ) {
                continue;
            }
            if (!gapX && !gapZ) {
                gapX = dblX;
                gapZ = dblZ && !dblX;
            }
            int outDx = 0;
            int outDz = 0;
            if (gapX) {
                outDz = outward(floor, dx, dz, false);
            } else {
                outDx = outward(floor, dx, dz, true);
            }
            if (outDx == 0 && outDz == 0) {
                continue;
            }
            // prefer doors on the +Z (south) face, then any outer door
            int score = (outDz > 0 ? 100 : 0) + Math.abs(dx) * -1 + Math.abs(dz);
            if (score > bestScore) {
                bestScore = score;
                best = new int[]{dx, dz, outDx, outDz};
            }
        }
        return best;
    }

    private static int outward(Set<Long> floor, int dx, int dz, boolean alongX) {
        // outside is the direction with fewer floor cells beyond the door
        int plus = 0;
        int minus = 0;
        for (int i = 1; i <= 3; i++) {
            if (alongX) {
                plus += floor.contains(key(dx + i, dz)) ? 1 : 0;
                minus += floor.contains(key(dx - i, dz)) ? 1 : 0;
            } else {
                plus += floor.contains(key(dx, dz + i)) ? 1 : 0;
                minus += floor.contains(key(dx, dz - i)) ? 1 : 0;
            }
        }
        if (plus == minus) {
            return 1;
        }
        return plus < minus ? 1 : -1;
    }

    private static boolean isWallLike(BlueprintMaterial m) {
        return m == BlueprintMaterial.WOOD_PLANK || m == BlueprintMaterial.WOOD_LOG
                || m == BlueprintMaterial.STONE_WALL || m == BlueprintMaterial.STONE_FLOOR
                || m == BlueprintMaterial.PLASTER;
    }

    /** Applies mirror then rotation like {@link BuildingBlueprint#transformedBlocks}, including the outward step. */
    static int[] transform(int dx, int dz, int outDx, int outDz, int rotationSteps, boolean mirrored) {
        int x = dx + outDx;
        int z = dz + outDz;
        if (mirrored) {
            x = -x;
        }
        int rot = Math.floorMod(rotationSteps, 4);
        int rx;
        int rz;
        switch (rot) {
            case 1 -> { rx = -z; rz = x; }
            case 2 -> { rx = -x; rz = -z; }
            case 3 -> { rx = z; rz = -x; }
            default -> { rx = x; rz = z; }
        }
        return new int[]{rx, rz};
    }

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    /** Nearest building whose footprint contains or is within {@code radius} of the point. */
    public static Optional<ColonyBuilding> buildingNear(List<ColonyBuilding> buildings, double x, double z, double radius) {
        ColonyBuilding best = null;
        double bestD = Double.MAX_VALUE;
        if (buildings == null) {
            return Optional.empty();
        }
        for (ColonyBuilding b : buildings) {
            if (b == null) {
                continue;
            }
            FootprintBox box = b.getFootprint();
            double d;
            if (box != null && box.containsXZ((int) Math.floor(x), (int) Math.floor(z))) {
                d = 0.0;
            } else {
                double ddx = b.getAnchorX() + 0.5 - x;
                double ddz = b.getAnchorZ() + 0.5 - z;
                d = Math.sqrt(ddx * ddx + ddz * ddz);
            }
            if (d <= radius && d < bestD) {
                bestD = d;
                best = b;
            }
        }
        return Optional.ofNullable(best);
    }
}
