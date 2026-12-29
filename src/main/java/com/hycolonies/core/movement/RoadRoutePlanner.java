package com.hycolonies.core.movement;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * MineColonies-style road preference for colonist walking.
 *
 * <p>Hytale 0.8.3's native A* ({@code AStarBase.measureWalkCost}) charges plain distance per step and
 * its evaluator ({@code AStarEvaluator}) only estimates distance to the goal, so per-block costs
 * cannot be injected. Instead this planner runs its own weighted A* over the surface columns around
 * the colony: road blocks are cheap, grass/flowers/gardens cost more, crops and farmland cost a lot.
 * The resulting route is simplified into waypoints that are fed one by one to the native pathfinder
 * (via the NPC leash point). The route leaves the road only for the short approach at each end.</p>
 */
public final class RoadRoutePlanner {

    public enum Terrain {
        ROAD,
        NORMAL,
        GRASS,
        CROP,
        BLOCKED
    }

    /** Surface sampler: returns the block id of the ground block of column (x, z), and whether it can be walked on. */
    public interface SurfaceSampler {
        String groundBlockId(int x, int z);

        /** Standing height (feet Y) of column (x, z). */
        int standY(int x, int z);
    }

    public record CostSettings(
            double roadCostMultiplier,
            double grassCostMultiplier,
            double cropCostMultiplier,
            List<String> roadBlockIds,
            int maxSearchRadius
    ) {
        public static CostSettings defaults() {
            return new CostSettings(0.4, 3.0, 12.0, List.of(), 72);
        }

        public CostSettings normalized() {
            double road = roadCostMultiplier > 0.0 && roadCostMultiplier <= 1.0 ? roadCostMultiplier : 0.4;
            double grass = grassCostMultiplier >= 1.0 ? grassCostMultiplier : 3.0;
            double crop = cropCostMultiplier >= grass ? cropCostMultiplier : Math.max(grass, 12.0);
            int radius = Math.max(16, Math.min(160, maxSearchRadius <= 0 ? 72 : maxSearchRadius));
            return new CostSettings(road, grass, crop, roadBlockIds == null ? List.of() : List.copyOf(roadBlockIds), radius);
        }
    }

    public record Waypoint(double x, double y, double z) {
    }

    public record Route(List<Waypoint> waypoints, boolean usedRoad, double cost) {
        public boolean isDirect() {
            return waypoints.size() <= 1;
        }
    }

    private static final int[][] NEIGHBORS = {
            {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
    };
    private static final int MAX_STEP_UP = 1;

    private RoadRoutePlanner() {
    }

    public static Terrain classify(String blockId, List<String> extraRoadIds) {
        if (blockId == null || blockId.isBlank()) {
            return Terrain.NORMAL;
        }
        String id = blockId.toLowerCase(Locale.ROOT);
        if (extraRoadIds != null) {
            for (String road : extraRoadIds) {
                if (road != null && !road.isBlank() && id.equals(road.toLowerCase(Locale.ROOT))) {
                    return Terrain.ROAD;
                }
            }
        }
        if (containsAny(id, "water", "lava", "trunk", "_log", "leaves", "fence", "wall", "campfire", "brazier",
                "chest", "crate", "window", "lantern")) {
            // tree trunks and fences block; walls are usually buildings. Liquids are avoided.
            return Terrain.BLOCKED;
        }
        if (containsAny(id, "farmland", "tilled", "crop", "wheat", "carrot", "lettuce", "corn", "potato",
                "cabbage", "pumpkin", "cotton", "berry", "seedling", "sapling", "_plant_crop")) {
            return Terrain.CROP;
        }
        // Real 0.8.3 road surfaces: Soil_Pathway (+_Half/_Quarter), *_Cobble, *_Gravel, Soil_Pebbles,
        // brick paving and plank floors. Roof pieces (*_Roof) are never roads.
        if (!id.contains("roof") && containsAny(id, "path", "cobble", "gravel", "pebble", "brick", "plank", "road",
                "pavement", "tile", "slab")) {
            return Terrain.ROAD;
        }
        if (containsAny(id, "grass", "flower", "bush", "shrub", "fern", "moss", "garden", "soil_dirt_grass")) {
            return Terrain.GRASS;
        }
        return Terrain.NORMAL;
    }

    private static boolean containsAny(String id, String... keys) {
        for (String k : keys) {
            if (id.contains(k)) {
                return true;
            }
        }
        return false;
    }

    public static double costOf(Terrain t, CostSettings s) {
        return switch (t) {
            case ROAD -> s.roadCostMultiplier();
            case GRASS -> s.grassCostMultiplier();
            case CROP -> s.cropCostMultiplier();
            case BLOCKED -> 6.0;
            case NORMAL -> 1.0;
        };
    }

    /**
     * Plans a route from (sx, sz) to (gx, gz). Returns a direct route (single destination waypoint)
     * when no road is found nearby or the weighted route is not better than going straight.
     *
     * @param finalApproach optional door/entrance point appended after the road route; may be null
     */
    public static Route plan(
            SurfaceSampler sampler,
            int sx, int sz,
            int gx, int gz,
            int[] finalApproach,
            CostSettings settings
    ) {
        CostSettings s = (settings == null ? CostSettings.defaults() : settings).normalized();
        double destX = finalApproach != null ? finalApproach[0] + 0.5 : gx + 0.5;
        double destZ = finalApproach != null ? finalApproach[2] + 0.5 : gz + 0.5;
        int destY = finalApproach != null ? finalApproach[1] : sampler.standY(gx, gz);
        Waypoint destination = new Waypoint(destX, destY, destZ);
        Route direct = new Route(List.of(destination), false, 0.0);

        int margin = 12;
        int minX = Math.min(sx, gx) - margin;
        int maxX = Math.max(sx, gx) + margin;
        int minZ = Math.min(sz, gz) - margin;
        int maxZ = Math.max(sz, gz) + margin;
        int radius = s.maxSearchRadius();
        if (maxX - minX > 2 * radius) {
            int cx = (sx + gx) / 2;
            minX = cx - radius;
            maxX = cx + radius;
        }
        if (maxZ - minZ > 2 * radius) {
            int cz = (sz + gz) / 2;
            minZ = cz - radius;
            maxZ = cz + radius;
        }
        if (sx < minX || sx > maxX || sz < minZ || sz > maxZ || gx < minX || gx > maxX || gz < minZ || gz > maxZ) {
            return direct;
        }

        int w = maxX - minX + 1;
        int h = maxZ - minZ + 1;
        int n = w * h;
        Terrain[] terrain = new Terrain[n];
        int[] stand = new int[n];
        boolean anyRoad = false;
        for (int z = minZ; z <= maxZ; z++) {
            for (int x = minX; x <= maxX; x++) {
                int i = (z - minZ) * w + (x - minX);
                terrain[i] = classify(sampler.groundBlockId(x, z), s.roadBlockIds());
                stand[i] = sampler.standY(x, z);
                anyRoad |= terrain[i] == Terrain.ROAD;
            }
        }
        if (!anyRoad) {
            return direct;
        }

        int start = (sz - minZ) * w + (sx - minX);
        int goal = (gz - minZ) * w + (gx - minX);
        double[] g = new double[n];
        int[] prev = new int[n];
        Arrays.fill(g, Double.POSITIVE_INFINITY);
        Arrays.fill(prev, -1);
        boolean[] closed = new boolean[n];
        g[start] = 0.0;
        double minCost = Math.min(1.0, s.roadCostMultiplier());
        PriorityQueue<long[]> open = new PriorityQueue<>((a, b) -> Double.compare(Double.longBitsToDouble(a[1]), Double.longBitsToDouble(b[1])));
        open.add(new long[]{start, Double.doubleToLongBits(heuristic(start, goal, w, minCost))});

        while (!open.isEmpty()) {
            int cur = (int) open.poll()[0];
            if (closed[cur]) {
                continue;
            }
            closed[cur] = true;
            if (cur == goal) {
                break;
            }
            int cx = cur % w;
            int cz = cur / w;
            for (int[] nb : NEIGHBORS) {
                int nx = cx + nb[0];
                int nz = cz + nb[1];
                if (nx < 0 || nz < 0 || nx >= w || nz >= h) {
                    continue;
                }
                int ni = nz * w + nx;
                if (closed[ni]) {
                    continue;
                }
                boolean diagonal = nb[0] != 0 && nb[1] != 0;
                if (diagonal) {
                    // don't cut corners through blocked columns
                    if (terrain[cz * w + nx] == Terrain.BLOCKED || terrain[nz * w + cx] == Terrain.BLOCKED) {
                        continue;
                    }
                }
                int dy = Math.abs(stand[ni] - stand[cur]);
                if (dy > MAX_STEP_UP + 2) {
                    continue;
                }
                double step = diagonal ? Math.sqrt(2.0) : 1.0;
                // entering cost: average of the two cells; start/goal cells themselves are not penalized heavily
                double cellCost = (costOf(terrain[cur], s) + costOf(terrain[ni], s)) / 2.0;
                if (ni == goal || cur == start) {
                    cellCost = Math.min(cellCost, 1.0);
                }
                double ng = g[cur] + step * cellCost + dy * 0.5;
                if (ng < g[ni]) {
                    g[ni] = ng;
                    prev[ni] = cur;
                    open.add(new long[]{ni, Double.doubleToLongBits(ng + heuristic(ni, goal, w, minCost))});
                }
            }
        }
        if (prev[goal] < 0 && goal != start) {
            return direct;
        }

        List<int[]> cells = new ArrayList<>();
        for (int c = goal; c >= 0; c = prev[c]) {
            cells.add(new int[]{c % w + minX, c / w + minZ, stand[c]});
            if (c == start) {
                break;
            }
        }
        java.util.Collections.reverse(cells);

        int roadCells = 0;
        for (int[] c : cells) {
            int i = (c[1] - minZ) * w + (c[0] - minX);
            if (terrain[i] == Terrain.ROAD) {
                roadCells++;
            }
        }
        if (roadCells == 0) {
            return direct;
        }

        List<Waypoint> waypoints = simplify(cells, terrain, minX, minZ, w);
        // replace last waypoint by the exact destination (door/entrance or target block)
        if (!waypoints.isEmpty()) {
            waypoints.remove(waypoints.size() - 1);
        }
        if (finalApproach != null) {
            // road route ends at the road tile nearest the door; then the door; then the actual target if different
            waypoints.add(new Waypoint(finalApproach[0] + 0.5, finalApproach[1], finalApproach[2] + 0.5));
            if (finalApproach[0] != gx || finalApproach[2] != gz) {
                waypoints.add(new Waypoint(gx + 0.5, sampler.standY(gx, gz), gz + 0.5));
            }
        } else {
            waypoints.add(destination);
        }
        return new Route(List.copyOf(waypoints), true, g[goal]);
    }

    private static double heuristic(int a, int b, int w, double minCost) {
        int dx = Math.abs(a % w - b % w);
        int dz = Math.abs(a / w - b / w);
        int diag = Math.min(dx, dz);
        int straight = Math.max(dx, dz) - diag;
        return (diag * Math.sqrt(2.0) + straight) * minCost;
    }

    /** Keeps turning points and road entry/exit points only. */
    private static List<Waypoint> simplify(List<int[]> cells, Terrain[] terrain, int minX, int minZ, int w) {
        List<Waypoint> out = new ArrayList<>();
        if (cells.isEmpty()) {
            return out;
        }
        out.add(wp(cells.get(0)));
        int lastDirX = Integer.MIN_VALUE;
        int lastDirZ = Integer.MIN_VALUE;
        Terrain lastTerrain = null;
        for (int i = 1; i < cells.size(); i++) {
            int[] a = cells.get(i - 1);
            int[] b = cells.get(i);
            int dirX = Integer.signum(b[0] - a[0]);
            int dirZ = Integer.signum(b[1] - a[1]);
            Terrain t = terrain[(b[1] - minZ) * w + (b[0] - minX)];
            boolean turn = lastDirX != Integer.MIN_VALUE && (dirX != lastDirX || dirZ != lastDirZ);
            boolean terrainChange = lastTerrain != null && (t == Terrain.ROAD) != (lastTerrain == Terrain.ROAD);
            if (turn || terrainChange) {
                out.add(wp(a));
            }
            lastDirX = dirX;
            lastDirZ = dirZ;
            lastTerrain = t;
        }
        out.add(wp(cells.get(cells.size() - 1)));
        return out;
    }

    private static Waypoint wp(int[] c) {
        return new Waypoint(c[0] + 0.5, c[2], c[1] + 0.5);
    }

    /**
     * Picks the steering point for this tick: the furthest waypoint along the route that is within
     * {@code lookahead} blocks, skipping waypoints already reached. Returns the index.
     */
    public static int selectSteeringIndex(List<Waypoint> waypoints, int currentIndex, double px, double pz,
                                          double reach, double lookahead) {
        if (waypoints == null || waypoints.isEmpty()) {
            return -1;
        }
        int idx = Math.max(0, Math.min(currentIndex, waypoints.size() - 1));
        while (idx < waypoints.size() - 1 && horiz(waypoints.get(idx), px, pz) <= reach) {
            idx++;
        }
        int chosen = idx;
        double travelled = horiz(waypoints.get(idx), px, pz);
        for (int j = idx + 1; j < waypoints.size(); j++) {
            travelled += horiz(waypoints.get(j), waypoints.get(j - 1).x(), waypoints.get(j - 1).z());
            if (travelled > lookahead) {
                break;
            }
            chosen = j;
        }
        return chosen;
    }

    private static double horiz(Waypoint a, double px, double pz) {
        double dx = a.x() - px;
        double dz = a.z() - pz;
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** Debug helper: counts terrain classes along a route. */
    public static Map<Terrain, Integer> terrainHistogram(SurfaceSampler sampler, Route route, List<String> roads) {
        Map<Terrain, Integer> hist = new HashMap<>();
        for (Waypoint p : route.waypoints()) {
            Terrain t = classify(sampler.groundBlockId((int) Math.floor(p.x()), (int) Math.floor(p.z())), roads);
            hist.merge(t, 1, Integer::sum);
        }
        return hist;
    }
}
