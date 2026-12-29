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
}
