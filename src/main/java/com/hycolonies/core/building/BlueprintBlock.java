package com.hycolonies.core.building;

/**
 * Single relative block placement inside a building blueprint after rotation/mirror transform.
 *
 * @param facing direction the slope descends toward, already transformed with the building's
 *               rotation/mirror; {@code null} when the palette entry has no {@code :FACE} suffix
 *               (default block orientation, same behaviour as before facings existed)
 */
public record BlueprintBlock(
        int dx,
        int dy,
        int dz,
        BlueprintMaterial material,
        BuildStage stage,
        BlockFacing facing
) {
    /** Block without an explicit facing (default orientation). */
    public BlueprintBlock(int dx, int dy, int dz, BlueprintMaterial material, BuildStage stage) {
        this(dx, dy, dz, material, stage, null);
    }

    public boolean hasFacing() {
        return facing != null;
    }

    /** Native Hytale rotation index to place this block with (0 when no facing is set). */
    public int nativeRotationIndex() {
        if (material == BlueprintMaterial.STAIRS_STONE || material == BlueprintMaterial.STAIRS_WOOD) {
            // Stairs: :FACE is the direction the steps climb toward (roof :FACE is the descent direction).
            return BlockFacing.nativeStairRotationIndex(facing);
        }
        return BlockFacing.nativeRoofRotationIndex(facing);
    }
}
