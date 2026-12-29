package com.hycolonies.core.building;

import java.util.ArrayList;
import java.util.List;

/**
 * Multi-cell roof pieces (Hytale 0.8.3 hitboxes, verified against the vanilla block assets):
 * <ul>
 *   <li>{@code *_Steep} uses hitbox {@code Stairs_Steep}: Y 0..2, so it also occupies the cell directly
 *       above (1x2x1). Rotation around Y does not move that cell.</li>
 *   <li>{@code *_Shallow} uses hitbox {@code Stairs_Shallow}: Z -1..1, so it also occupies the cell on its
 *       high side (1x1x2). At rotation 0 the slope descends toward +Z (South) and the high side is -Z
 *       (North), i.e. opposite to the FACE direction. Yaw Ninety maps (x,z) to (z, 1-x), so the high-side
 *       cell turns clockwise with the facing: S -> (0,-1), E -> (-1,0), N -> (0,1), W -> (1,0).</li>
 *   <li>Regular and flat roof pieces fit in one cell.</li>
 * </ul>
 * The engine writes the extra cells as filler blocks carrying the roof's own block id, so world readers
 * see a roof block there. Those cells are part of the roof piece, not holes and not obstacles.
 */
public final class RoofPieceFootprint {

    private RoofPieceFootprint() {
    }

    public static boolean isSteep(BlueprintMaterial m) {
        return m == BlueprintMaterial.ROOF_STEEP || m == BlueprintMaterial.ROOF_SLATE_STEEP
                || m == BlueprintMaterial.ROOF_REDWOOD_STEEP;
    }

    public static boolean isShallow(BlueprintMaterial m) {
        return m == BlueprintMaterial.ROOF_SHALLOW || m == BlueprintMaterial.ROOF_SLATE_SHALLOW;
    }

    public static boolean isMultiCell(BlueprintMaterial m) {
        return isSteep(m) || isShallow(m);
    }

    public static boolean isRoof(BlueprintMaterial m) {
        return m != null && m.name().startsWith("ROOF");
    }

    /**
     * Offset of the extra cell occupied by this roof piece, or {@code null} for single-cell blocks.
     * {@code facing} is the already transformed slope direction (null = default, descending South).
     */
    public static int[] fillerOffset(BlueprintMaterial material, BlockFacing facing) {
        if (isSteep(material)) {
            return new int[]{0, 1, 0};
        }
        if (isShallow(material)) {
            BlockFacing descent = facing == null ? BlockFacing.SOUTH : facing;
            BlockFacing high = descent.opposite();
            return new int[]{high.dx(), 0, high.dz()};
        }
        return null;
    }

    /** Extra cell occupied by {@code block} (relative blueprint coordinates), or null. */
    public static int[] fillerCell(BlueprintBlock block) {
        if (block == null) {
            return null;
        }
        int[] off = fillerOffset(block.material(), block.facing());
        if (off == null) {
            return null;
        }
        return new int[]{block.dx() + off[0], block.dy() + off[1], block.dz() + off[2]};
    }

    /** All extra cells occupied by multi-cell roof pieces in {@code blocks}. */
    public static List<int[]> fillerCells(List<BlueprintBlock> blocks) {
        List<int[]> out = new ArrayList<>();
        if (blocks == null) {
            return out;
        }
        for (BlueprintBlock b : blocks) {
            int[] c = fillerCell(b);
            if (c != null) {
                out.add(c);
            }
        }
        return out;
    }

    /** True when a world block id read from a filler cell belongs to a roof piece (incl. corner/hollow states). */
    public static boolean isRoofBlockId(String blockId) {
        return blockId != null && blockId.toLowerCase(java.util.Locale.ROOT).contains("roof");
    }
}
