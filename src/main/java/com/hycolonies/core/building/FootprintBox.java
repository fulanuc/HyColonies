package com.hycolonies.core.building;

/**
 * Axis-aligned 3D reserved footprint of a building's maximum (level 4) size in world coordinates.
 */
public record FootprintBox(
        int minX,
        int maxX,
        int minY,
        int maxY,
        int minZ,
        int maxZ
) {
    public int width() {
        return maxX - minX + 1;
    }

    public int depth() {
        return maxZ - minZ + 1;
    }

    public int height() {
        return maxY - minY + 1;
    }

    public boolean containsXZ(int x, int z) {
        return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
    }

    public boolean contains3D(int x, int y, int z) {
        return containsXZ(x, z) && y >= minY && y <= maxY;
    }

    public boolean intersectsXZ(FootprintBox other) {
        if (other == null) {
            return false;
        }
        return this.minX <= other.maxX && this.maxX >= other.minX
                && this.minZ <= other.maxZ && this.maxZ >= other.minZ;
    }

    public int centerX() {
        return (minX + maxX) / 2;
    }

    public int centerZ() {
        return (minZ + maxZ) / 2;
    }
}
