package com.hycolonies.core.building;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure 3D greedy mesher that merges adjacent same-material blueprint blocks into rectangular
 * prisms so full-building translucent hologram previews stay compact and fast to send per player.
 */
public final class BlueprintGreedyMesher {

    public record MergedBox(
            int minX,
            int minY,
            int minZ,
            int maxX,
            int maxY,
            int maxZ,
            BlueprintMaterial material,
            BlockFacing facing
    ) {
        public MergedBox(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, BlueprintMaterial material) {
            this(minX, minY, minZ, maxX, maxY, maxZ, material, null);
        }

        public int sizeX() { return maxX - minX + 1; }
        public int sizeY() { return maxY - minY + 1; }
        public int sizeZ() { return maxZ - minZ + 1; }
        public double centerX() { return (minX + maxX + 1) * 0.5; }
        public double centerY() { return (minY + maxY + 1) * 0.5; }
        public double centerZ() { return (minZ + maxZ + 1) * 0.5; }
    }

    private record VoxelKey(int x, int y, int z) {}

    /** Merge key: same material and same slope facing (null facing merges with null facing only). */
    private record Cell(BlueprintMaterial material, BlockFacing facing) {}

    private BlueprintGreedyMesher() {
    }

    public static List<MergedBox> merge(List<BlueprintBlock> blocks) {
        if (blocks == null || blocks.isEmpty()) {
            return List.of();
        }
        Map<VoxelKey, Cell> grid = new HashMap<>(blocks.size() * 2);
        List<BlueprintBlock> sorted = new ArrayList<>(blocks.size());
        for (BlueprintBlock b : blocks) {
            if (b != null && b.material() != null && b.material() != BlueprintMaterial.AIR) {
                grid.put(new VoxelKey(b.dx(), b.dy(), b.dz()), new Cell(b.material(), b.facing()));
                sorted.add(b);
            }
        }
        sorted.sort((a, b) -> {
            int c = Integer.compare(a.dy(), b.dy());
            if (c != 0) return c;
            c = Integer.compare(a.dz(), b.dz());
            if (c != 0) return c;
            return Integer.compare(a.dx(), b.dx());
        });

        Set<VoxelKey> visited = new HashSet<>(sorted.size() * 2);
        List<MergedBox> boxes = new ArrayList<>();

        for (BlueprintBlock seed : sorted) {
            VoxelKey sk = new VoxelKey(seed.dx(), seed.dy(), seed.dz());
            if (visited.contains(sk)) {
                continue;
            }
            Cell mat = new Cell(seed.material(), seed.facing());
            int x0 = seed.dx(), y0 = seed.dy(), z0 = seed.dz();
            int x1 = x0, y1 = y0, z1 = z0;

            // Expand +X
            while (matches(grid, visited, x1 + 1, y0, z0, mat)) {
                x1++;
            }
            // Expand +Z
            outerZ:
            while (true) {
                for (int x = x0; x <= x1; x++) {
                    if (!matches(grid, visited, x, y0, z1 + 1, mat)) {
                        break outerZ;
                    }
                }
                z1++;
            }
            // Expand +Y
            outerY:
            while (true) {
                for (int z = z0; z <= z1; z++) {
                    for (int x = x0; x <= x1; x++) {
                        if (!matches(grid, visited, x, y1 + 1, z, mat)) {
                            break outerY;
                        }
                    }
                }
                y1++;
            }

            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    for (int x = x0; x <= x1; x++) {
                        visited.add(new VoxelKey(x, y, z));
                    }
                }
            }
            boxes.add(new MergedBox(x0, y0, z0, x1, y1, z1, mat.material(), mat.facing()));
        }

        return boxes;
    }

    private static boolean matches(
            Map<VoxelKey, Cell> grid,
            Set<VoxelKey> visited,
            int x,
            int y,
            int z,
            Cell mat
    ) {
        VoxelKey k = new VoxelKey(x, y, z);
        return !visited.contains(k) && mat.equals(grid.get(k));
    }
}
