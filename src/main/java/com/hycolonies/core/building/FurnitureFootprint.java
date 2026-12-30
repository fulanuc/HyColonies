package com.hycolonies.core.building;

import java.util.ArrayList;
import java.util.List;

/**
 * Interior furniture of the medieval pack (0.1.4).
 *
 * <p>FACE is the direction the front of the piece points; no suffix means South. Footprints below are
 * for FACE South, in blueprint coordinates (North = -Z, South = +Z, East = +X, West = -X), taken from
 * the real vanilla 0.8.3 hitboxes (the cells the engine fills with filler blocks). Since 0.1.6 the beds
 * extend in the FACE direction: the head is at the anchor and the body runs toward FACE. Turning the
 * face turns the footprint the same way the engine rotates the hitbox (yaw Ninety: (x, z) -&gt; (z, -x)):
 * S -&gt; E maps (dx, dz) to (dz, -dx); S -&gt; N to (-dx, -dz); S -&gt; W to (-dz, dx).</p>
 *
 * <p>The anchor cell is the blueprint cell itself. Extra cells are reserved: the builder places nothing
 * there, and blueprint validation reports any block written inside them.</p>
 */
public final class FurnitureFootprint {

    private FurnitureFootprint() {
    }

    public static boolean isFurniture(BlueprintMaterial m) {
        if (m == null) {
            return false;
        }
        return switch (m) {
            case BED_CRUDE, BED, TABLE, CHAIR, STOOL, SHELF, BOOKCASE, BARREL, WARDROBE,
                 BUILDER_BENCH, WORKBENCH, SAW_BENCH, FARM_BENCH, MAP, RUG, CANDLE, PLANTER,
                 COUNTER, TAVERN_BENCH, MUG -> true;
            default -> false;
        };
    }

    public static boolean isBed(BlueprintMaterial m) {
        return m == BlueprintMaterial.BED || m == BlueprintMaterial.BED_CRUDE;
    }

    /** Rug is walkable: not a wall and not an obstacle. */
    public static boolean isWalkable(BlueprintMaterial m) {
        return m == BlueprintMaterial.RUG;
    }

    /**
     * Height in blocks (2 = also occupies the cell above), from the hitbox top.
     * Bed_Village reaches Y 1.5 and Chair Y 1.25, so both occupy the cell above.
     * Bookcase and shelf use Block_Vertical_Half (Y up to 1), so they are 1 high.
     */
    public static int height(BlueprintMaterial m) {
        return switch (m) {
            case BED, CHAIR, WARDROBE, BUILDER_BENCH, FARM_BENCH -> 2;
            default -> 1;
        };
    }

    /** Footprint offsets (dx, dz) for FACE South, anchor first, from the real hitbox cells. */
    static int[][] baseFootprint(BlueprintMaterial m) {
        return switch (m) {
            // Bed_Crude: Z 0..1.95, one column.
            case BED_CRUDE -> new int[][]{{0, 0}, {0, 1}};
            // Bed_Village: X 0.35..1.70, Z 0.15..2.35 -> 2 columns by 3 rows toward +Z.
            case BED -> new int[][]{{0, 0}, {0, 1}, {0, 2}, {1, 0}, {1, 1}, {1, 2}};
            case TABLE -> new int[][]{{0, 0}, {1, 0}, {0, 1}, {1, 1}};
            case WARDROBE, COUNTER, TAVERN_BENCH, BUILDER_BENCH, WORKBENCH, SAW_BENCH, FARM_BENCH -> new int[][]{{0, 0}, {-1, 0}};
            default -> new int[][]{{0, 0}};
        };
    }

    public static int[] rotate(int dx, int dz, BlockFacing face) {
        if (face == null) {
            return new int[]{dx, dz};
        }
        return switch (face) {
            case SOUTH -> new int[]{dx, dz};
            case EAST -> new int[]{dz, -dx};
            case NORTH -> new int[]{-dx, -dz};
            case WEST -> new int[]{-dz, dx};
            default -> new int[]{dx, dz};
        };
    }

    /**
     * All cells occupied by the piece, as offsets (dx, dy, dz) from its anchor, anchor first.
     * {@code facing} is the already transformed face (null = South).
     */
    public static List<int[]> occupiedOffsets(BlueprintMaterial m, BlockFacing facing) {
        List<int[]> out = new ArrayList<>();
        if (!isFurniture(m)) {
            return out;
        }
        int h = height(m);
        for (int[] c : baseFootprint(m)) {
            int[] r = rotate(c[0], c[1], facing);
            out.add(new int[]{r[0], 0, r[1]});
        }
        if (h >= 2) {
            int n = out.size();
            for (int i = 0; i < n; i++) {
                int[] c = out.get(i);
                out.add(new int[]{c[0], 1, c[2]});
            }
        }
        return out;
    }

    /** Extra cells (everything except the anchor) occupied by a placed furniture block. */
    public static List<int[]> reservedCells(BlueprintBlock b) {
        List<int[]> out = new ArrayList<>();
        if (b == null || !isFurniture(b.material())) {
            return out;
        }
        List<int[]> all = occupiedOffsets(b.material(), b.facing());
        for (int i = 0; i < all.size(); i++) {
            int[] o = all.get(i);
            if (o[0] == 0 && o[1] == 0 && o[2] == 0) {
                continue;
            }
            out.add(new int[]{b.dx() + o[0], b.dy() + o[1], b.dz() + o[2]});
        }
        return out;
    }

    /**
     * Blueprint validation: reports furniture whose reserved cells contain another blueprint block
     * (AIR is not stored, so any block at that position is an overlap). Rug under furniture is also
     * reported only if it is in the same cell as a reserved extra cell.
     */
    public static List<String> findOverlaps(List<BlueprintBlock> blocks) {
        List<String> problems = new ArrayList<>();
        if (blocks == null) {
            return problems;
        }
        java.util.Map<String, BlueprintBlock> byPos = new java.util.HashMap<>();
        for (BlueprintBlock b : blocks) {
            byPos.put(b.dx() + "," + b.dy() + "," + b.dz(), b);
        }
        for (BlueprintBlock b : blocks) {
            for (int[] c : reservedCells(b)) {
                BlueprintBlock other = byPos.get(c[0] + "," + c[1] + "," + c[2]);
                if (other != null && other.material() != BlueprintMaterial.AIR) {
                    problems.add(b.material() + (b.facing() != null ? ":" + b.facing() : "") + " at ("
                            + b.dx() + "," + b.dy() + "," + b.dz() + ") overlaps " + other.material()
                            + " at (" + c[0] + "," + c[1] + "," + c[2] + ")");
                }
            }
        }
        return problems;
    }
}
