package com.hycolonies.core.building;

import java.util.Locale;
import java.util.Optional;

/**
 * Horizontal direction a sloped blueprint block (roof piece, stair) descends toward.
 *
 * <p>Blueprint palette syntax: {@code "MATERIAL"} (no facing, engine default orientation) or
 * {@code "MATERIAL:FACE"} with {@code FACE} one of {@code N}, {@code E}, {@code S}, {@code W}.</p>
 *
 * <p>World axes used by Hytale and by the blueprint grid: North = -Z, South = +Z, East = +X, West = -X.
 * Blueprint rows run north to south (increasing {@code dz} = south) and columns west to east.</p>
 *
 * <p>Blueprint transforms (see {@link BuildingBlueprint#transformedBlocks}): mirroring flips X, so
 * E &lt;-&gt; W; each {@code rotationSteps} is a 90-degree clockwise turn seen from above, so
 * N -&gt; E -&gt; S -&gt; W -&gt; N.</p>
 */
public enum BlockFacing {
    NORTH(0, -1),
    EAST(1, 0),
    SOUTH(0, 1),
    WEST(-1, 0),
    /** Horizontal trunk/beam along X. */
    AXIS_X(1, 0),
    /** Horizontal trunk/beam along Z. */
    AXIS_Z(0, 1),
    /** Upper half slab. */
    TOP(0, 0),
    NORTH_INV(0, -1),
    EAST_INV(1, 0),
    SOUTH_INV(0, 1),
    WEST_INV(-1, 0);

    private final int dx;
    private final int dz;

    BlockFacing(int dx, int dz) {
        this.dx = dx;
        this.dz = dz;
    }

    public int dx() {
        return dx;
    }

    public int dz() {
        return dz;
    }

    /** Parses {@code N/E/S/W} (also NORTH/EAST/SOUTH/WEST), case-insensitive. */
    public static Optional<BlockFacing> parse(String text) {
        if (text == null) {
            return Optional.empty();
        }
        return switch (text.trim().toUpperCase(Locale.ROOT)) {
            case "N", "NORTH" -> Optional.of(NORTH);
            case "E", "EAST" -> Optional.of(EAST);
            case "S", "SOUTH" -> Optional.of(SOUTH);
            case "W", "WEST" -> Optional.of(WEST);
            case "X" -> Optional.of(AXIS_X);
            case "Z" -> Optional.of(AXIS_Z);
            case "TOP" -> Optional.of(TOP);
            case "N_INV", "NORTH_INV" -> Optional.of(NORTH_INV);
            case "E_INV", "EAST_INV" -> Optional.of(EAST_INV);
            case "S_INV", "SOUTH_INV" -> Optional.of(SOUTH_INV);
            case "W_INV", "WEST_INV" -> Optional.of(WEST_INV);
            default -> Optional.empty();
        };
    }

    public BlockFacing opposite() {
        return switch (this) {
            case NORTH -> SOUTH;
            case SOUTH -> NORTH;
            case EAST -> WEST;
            case WEST -> EAST;
            case AXIS_X, AXIS_Z, TOP -> this;
            case NORTH_INV -> SOUTH_INV;
            case SOUTH_INV -> NORTH_INV;
            case EAST_INV -> WEST_INV;
            case WEST_INV -> EAST_INV;
        };
    }

    /** One 90-degree clockwise step seen from above: N -&gt; E -&gt; S -&gt; W -&gt; N. */
    public BlockFacing rotateClockwise() {
        return switch (this) {
            case NORTH -> EAST;
            case EAST -> SOUTH;
            case SOUTH -> WEST;
            case WEST -> NORTH;
            case AXIS_X -> AXIS_Z;
            case AXIS_Z -> AXIS_X;
            case TOP -> TOP;
            case NORTH_INV -> EAST_INV;
            case EAST_INV -> SOUTH_INV;
            case SOUTH_INV -> WEST_INV;
            case WEST_INV -> NORTH_INV;
        };
    }

    /** Mirror across the vertical plane X = 0 (the blueprint {@code mirrored} flag flips dx). */
    public BlockFacing mirrorX() {
        return switch (this) {
            case EAST -> WEST;
            case WEST -> EAST;
            case EAST_INV -> WEST_INV;
            case WEST_INV -> EAST_INV;
            case AXIS_X, AXIS_Z, TOP -> this;
            default -> this;
        };
    }

    /**
     * Applies the same transform as {@link BuildingBlueprint#transformedBlocks}: mirror first
     * (if {@code mirrored}), then {@code rotationSteps} clockwise quarter turns.
     */
    public BlockFacing transform(int rotationSteps, boolean mirrored) {
        BlockFacing f = mirrored ? mirrorX() : this;
        int rot = Math.floorMod(rotationSteps, 4);
        for (int i = 0; i < rot; i++) {
            f = f.rotateClockwise();
        }
        return f;
    }

    /*
     * Native Hytale block rotation (Server 0.8.3), verified against the decompiled server jar and the
     * vanilla roof models:
     *
     * - BlockOperations.setBlock(chunkStore, sectionRef, x, y, z, blockId, blockType, rotationIndex,
     *   filler, settings) stores rotationIndex in the BlockSection; it is a RotationTuple index.
     * - Roof pieces use VariantRotation "NESW" (Wood_Softwood_Roof*) or "UpDownNESW"
     *   (Rock_Slate_Brick_Roof*). Yaw-only tuples: index 0 = yaw None, 1 = Ninety, 2 = OneEighty,
     *   3 = TwoSeventy. Rotation.rotateY maps +Z to +X for Ninety, to -Z for OneEighty and to -X
     *   for TwoSeventy, i.e. each 90-degree step turns the block clockwise seen from above.
     * - The default (index 0) roof model (Slope_Hay, Slope_Hay_Steep/Shallow, Metal_Roof and its
     *   Steep/Shallow variants) is high on the -Z side and low on the +Z side, and the Stairs hitbox
     *   has its tall half at Z 0..0.5. So the default slope descends toward +Z = South.
     * - The wood roofs list Supporting.North (the tall back rests against the block to the north),
     *   and the roof connected-block template tags the North face as "RoofFace" with north at Z -1.
     *
     * Therefore the native rotation index for a desired descent direction is:
     *   S (default) -> 0,  E -> 1,  N -> 2,  W -> 3;  no facing -> 0 (unchanged behaviour).
     */
    public static final int NATIVE_ROTATION_DEFAULT = 0;

    /** Native {@code setBlock} rotation index that makes a roof piece descend toward this facing. */
    public int nativeRoofRotationIndex() {
        return switch (this) {
            case SOUTH -> 0;
            case EAST -> 1;
            case NORTH -> 2;
            case WEST -> 3;
            case AXIS_X, AXIS_Z, TOP, NORTH_INV, EAST_INV, SOUTH_INV, WEST_INV -> 0;
        };
    }

    /**
     * Native rotation index for a stair whose {@code :FACE} is the direction the steps climb toward
     * (0.1.5 convention). The default stair model is tall on the -Z (north) half, so walking north
     * goes up: default index 0 climbs toward North. Yaw Ninety maps the north vector (0,-1) to
     * (-1,0) = West, so index 1 climbs West, index 2 climbs South and index 3 climbs East.
     * N -> 0, W -> 1, S -> 2, E -> 3.
     */
    public int nativeStairRotationIndex() {
        return switch (this) {
            case NORTH -> 0;
            case WEST -> 1;
            case SOUTH -> 2;
            case EAST -> 3;
            case NORTH_INV -> 8;
            case WEST_INV -> 9;
            case SOUTH_INV -> 10;
            case EAST_INV -> 11;
            case AXIS_X, AXIS_Z, TOP -> 0;
        };
    }

    /** Stair rotation for a (possibly absent) facing; {@code null} keeps the default (climbs north). */
    public static int nativeStairRotationIndex(BlockFacing facing) {
        return facing == null ? NATIVE_ROTATION_DEFAULT : facing.nativeStairRotationIndex();
    }

    /** Native rotation index for a (possibly absent) facing; {@code null} keeps the default orientation. */
    public static int nativeRoofRotationIndex(BlockFacing facing) {
        return facing == null ? NATIVE_ROTATION_DEFAULT : facing.nativeRoofRotationIndex();
    }
}
