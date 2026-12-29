package com.hycolonies.core.building;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Orients thin wall panels (windows, doors, wall signs, shelves) that have no {@code :FACE}.
 *
 * <p>At native rotation 0 the Village window, door and side sign hitboxes are thin in Z
 * (Z 0.4..0.6) and span X, so the panel lies in a wall that runs along X. Yaw Ninety
 * (rotation index 1) turns the thin axis to X, so the panel lies in a wall that runs along Z.
 * Index 2 (180) and 3 (270) repeat those two planes.
 *
 * <p>The wall direction comes from the solid wall neighbours on the same layer, after the
 * blueprint rotation/mirror has already been applied to the coordinates:
 * solid neighbours in ±X mean the wall runs along X; solid neighbours in ±Z mean it runs along Z.
 *
 * <p>{@code GLASS:FACE} (and DOOR/SIGN/SHELF {@code :FACE}) stays an override. For a panel, FACE is
 * the direction the face points, perpendicular to the wall: N/S = wall along X, E/W = wall along Z.
 */
public final class PanelOrientation {

    private PanelOrientation() {
    }

    public static boolean isPanel(BlueprintMaterial m) {
        return m == BlueprintMaterial.GLASS || m == BlueprintMaterial.DOOR || m == BlueprintMaterial.SIGN
                || m == BlueprintMaterial.WINDOW_TAVERN;
    }

    public static boolean isWallShelf(BlueprintMaterial m) {
        return m == BlueprintMaterial.SHELF || m == BlueprintMaterial.BOOKCASE;
    }

    static boolean isWallSolid(BlueprintMaterial m) {
        return m == BlueprintMaterial.WOOD_PLANK || m == BlueprintMaterial.WOOD_LOG
                || m == BlueprintMaterial.STONE_WALL || m == BlueprintMaterial.PLASTER
                || m == BlueprintMaterial.GLASS || m == BlueprintMaterial.DOOR
                || m == BlueprintMaterial.ORE_BLOCK;
    }

    private static long key(int x, int y, int z) {
        return ((long) (x + 512) << 40) | ((long) (y + 512) << 20) | (long) (z + 512);
    }

    /** Returns a copy of {@code blocks} with missing panel/shelf facings filled from the wall neighbours. */
    public static List<BlueprintBlock> orient(List<BlueprintBlock> blocks) {
        if (blocks == null || blocks.isEmpty()) {
            return blocks;
        }
        Map<Long, BlueprintMaterial> at = new HashMap<>();
        for (BlueprintBlock b : blocks) {
            at.put(key(b.dx(), b.dy(), b.dz()), b.material());
        }
        List<BlueprintBlock> out = new ArrayList<>(blocks.size());
        for (BlueprintBlock b : blocks) {
            if (b.facing() == null && isHorizontalTimber(b.material())) {
                BlockFacing axis = timberAxis(at, b);
                out.add(axis == null ? b : new BlueprintBlock(b.dx(), b.dy(), b.dz(), b.material(), b.stage(), axis));
                continue;
            }
            if (b.facing() != null || !(isPanel(b.material()) || isWallShelf(b.material()))) {
                out.add(b);
                continue;
            }
            BlockFacing f = isWallShelf(b.material())
                    ? shelfFacing(at, b)
                    : panelFacing(at, b);
            out.add(f == null ? b : new BlueprintBlock(b.dx(), b.dy(), b.dz(), b.material(), b.stage(), f));
        }
        return out;
    }

    static boolean isHorizontalTimber(BlueprintMaterial m) {
        return m == BlueprintMaterial.WOOD_LOG || m == BlueprintMaterial.WOOD_BEAM
                || m == BlueprintMaterial.BEAM_GOLDENWOOD;
    }

    private static boolean timber(Map<Long, BlueprintMaterial> at, int x, int y, int z) {
        BlueprintMaterial m = at.get(key(x, y, z));
        return m != null && isHorizontalTimber(m);
    }

    /**
     * Facade belts are written as plain WOOD_LOG/WOOD_BEAM. A straight run has timber
     * neighbours on exactly one horizontal axis, so lay that piece along the run.
     * Corners (both axes) and isolated posts stay vertical.
     */
    static BlockFacing timberAxis(Map<Long, BlueprintMaterial> at, BlueprintBlock b) {
        int x = b.dx();
        int y = b.dy();
        int z = b.dz();
        boolean alongX = timber(at, x - 1, y, z) || timber(at, x + 1, y, z);
        boolean alongZ = timber(at, x, y, z - 1) || timber(at, x, y, z + 1);
        if (alongX == alongZ) {
            return null;
        }
        return alongX ? BlockFacing.AXIS_X : BlockFacing.AXIS_Z;
    }

    private static boolean solid(Map<Long, BlueprintMaterial> at, int x, int y, int z) {
        BlueprintMaterial m = at.get(key(x, y, z));
        return m != null && isWallSolid(m);
    }

    /** SOUTH (index 0) when the wall runs along X; EAST (index 1) when it runs along Z. */
    static BlockFacing panelFacing(Map<Long, BlueprintMaterial> at, BlueprintBlock b) {
        int x = b.dx();
        int y = b.dy();
        int z = b.dz();
        int alongX = (solid(at, x - 1, y, z) ? 1 : 0) + (solid(at, x + 1, y, z) ? 1 : 0);
        int alongZ = (solid(at, x, y, z - 1) ? 1 : 0) + (solid(at, x, y, z + 1) ? 1 : 0);
        if (alongX == alongZ) {
            return null;
        }
        return alongX > alongZ ? BlockFacing.SOUTH : BlockFacing.EAST;
    }

    /**
     * Shelf back sits against the wall; FACE is the front, away from that wall.
     * Default (FACE S, index 0) has the shelf body in Z 0..0.5, back toward north.
     */
    static BlockFacing shelfFacing(Map<Long, BlueprintMaterial> at, BlueprintBlock b) {
        int x = b.dx();
        int y = b.dy();
        int z = b.dz();
        boolean n = solid(at, x, y, z - 1);
        boolean s = solid(at, x, y, z + 1);
        boolean e = solid(at, x + 1, y, z);
        boolean w = solid(at, x - 1, y, z);
        int count = (n ? 1 : 0) + (s ? 1 : 0) + (e ? 1 : 0) + (w ? 1 : 0);
        if (count != 1) {
            // Ambiguous: fall back to the wall-plane rule only when one axis dominates.
            BlockFacing plane = panelFacing(at, b);
            return plane;
        }
        if (n) return BlockFacing.SOUTH;
        if (s) return BlockFacing.NORTH;
        if (w) return BlockFacing.EAST;
        return BlockFacing.WEST;
    }
}
