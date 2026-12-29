package com.hycolonies.core.colonist;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.building.BlueprintBlock;
import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.BuildingManager;
import com.hycolonies.core.building.ColonyBuilding;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Pure-core planner for night-time colony campfire gatherings.
 *
 * <p>At night, non-working colonists (excluding {@link WorkerRole#GUARD} who keep their posts,
 * and excluding any Builder actively working on a lit construction site) gather around a campfire
 * near the Town Hall and sit facing the fire:</p>
 * <ol>
 *   <li>Dedicated chairs/benches near the fire first ({@link SeatKind#CHAIR_OR_BENCH})</li>
 *   <li>Tree stumps/log blocks near the fire second ({@link SeatKind#STUMP_OR_LOG})</li>
 *   <li>Concentric rings on the ground around the fire ({@code ring 1, 2, ... up to maxRings})</li>
 * </ol>
 */
public final class NightGatheringPlanner {

    public static final int DEFAULT_SEAT_SCAN_RADIUS = 8;

    public enum SeatKind {
        CHAIR_OR_BENCH(1),
        STUMP_OR_LOG(2),
        GROUND_RING(3);

        private final int priority;

        SeatKind(int priority) {
            this.priority = priority;
        }

        public int getPriority() {
            return priority;
        }
    }

    public record SeatCandidate(int x, int y, int z, SeatKind kind, String blockId) {
        public double distanceSqTo(int fx, int fz) {
            double dx = x - fx;
            double dz = z - fz;
            return dx * dx + dz * dz;
        }
    }

    public record GatheringSlot(
            String colonistId,
            double x,
            double y,
            double z,
            float yawRadians,
            SeatKind seatKind,
            int ringIndex
    ) {
    }

    private NightGatheringPlanner() {
    }

    /**
     * Classifies whether a block ID represents a preferred seat (chair/bench or stump/log).
     */
    public static SeatKind classifySeatBlock(String blockId) {
        if (blockId == null || blockId.isBlank()) {
            return null;
        }
        String norm = blockId.toLowerCase(Locale.ROOT);
        // "Bench_*" ids are crafting stations (Bench_Campfire, Bench_Furnace...), not seats.
        boolean seatBench = norm.contains("bench") && !norm.startsWith("bench_");
        if (norm.contains("chair") || seatBench || norm.contains("stool")
                || norm.contains("seat") || norm.contains("couch") || norm.contains("sofa")
                || norm.contains("throne")) {
            return SeatKind.CHAIR_OR_BENCH;
        }
        if (norm.contains("stump") || norm.contains("trunk") || norm.contains("_log")
                || norm.endsWith("log")) {
            return SeatKind.STUMP_OR_LOG;
        }
        return null;
    }

    public static boolean isCampfireBlock(String blockId) {
        if (blockId == null || blockId.isBlank()) {
            return false;
        }
        String norm = blockId.toLowerCase(Locale.ROOT);
        // The vanilla lit campfire block in 0.8.3 is Furniture_Crude_Brazier; Bench_Campfire is the cooking station.
        return norm.contains("campfire") || norm.contains("bonfire") || norm.contains("firepit")
                || norm.contains("hearth") || norm.contains("brazier");
    }

    /**
     * Locates the colony's gathering campfire near the Town Hall (checking live blocks first,
     * then the Town Hall blueprint's CAMPFIRE block, then a default front-plaza spot).
     */
    public static int[] findCampfireOrigin(ColonySite site, BuildingManager.BlockReader reader) {
        if (site == null) {
            return new int[]{0, 64, 0};
        }
        Optional<ColonyBuilding> optTh = site.findTownHall();
        int baseX = optTh.map(ColonyBuilding::getAnchorX).orElse(site.getX());
        int baseY = optTh.map(ColonyBuilding::getAnchorY).orElse(site.getY());
        int baseZ = optTh.map(ColonyBuilding::getAnchorZ).orElse(site.getZ());

        // 1. Check Town Hall blueprint CAMPFIRE block
        if (optTh.isPresent() && optTh.get().getLevel() > 0) {
            ColonyBuilding th = optTh.get();
            BlueprintRegistry reg = BlueprintRegistry.getInstance();
            BuildingBlueprint bp = reg.getBlueprint(th.getType(), th.getVariantId())
                    .orElse(reg.getDefault(th.getType()));
            for (BlueprintBlock b : bp.transformedBlocks(th.getLevel(), th.getRotationSteps(), th.isMirrored())) {
                if (b.material() == BlueprintMaterial.CAMPFIRE) {
                    return new int[]{th.getAnchorX() + b.dx(), th.getAnchorY() + b.dy(), th.getAnchorZ() + b.dz()};
                }
            }
        }

        // 2. Scan nearby world blocks for any player-placed campfire
        if (reader != null) {
            int radius = 12;
            double bestDist = Double.MAX_VALUE;
            int[] best = null;
            for (int dy = -2; dy <= 3; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    for (int dx = -radius; dx <= radius; dx++) {
                        int wx = baseX + dx;
                        int wy = baseY + dy;
                        int wz = baseZ + dz;
                        if (isCampfireBlock(reader.getBlockId(wx, wy, wz))) {
                            double d2 = dx * dx + dz * dz;
                            if (d2 < bestDist) {
                                bestDist = d2;
                                best = new int[]{wx, wy, wz};
                            }
                        }
                    }
                }
            }
            if (best != null) {
                return best;
            }
        }

        // 3. Default gathering spot in front of Town Hall / colony center
        return new int[]{baseX, baseY + 1, baseZ + 5};
    }

    /**
     * Scans nearby blocks around the campfire for preferred seat candidates (chairs/benches, stumps/logs).
     */
    public static List<SeatCandidate> scanNearbySeats(
            int fireX,
            int fireY,
            int fireZ,
            int radius,
            BuildingManager.BlockReader reader
    ) {
        List<SeatCandidate> seats = new ArrayList<>();
        if (reader == null) {
            return seats;
        }
        int r = Math.max(2, radius);
        for (int dy = -1; dy <= 1; dy++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dx = -r; dx <= r; dx++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    if (dx * dx + dz * dz > r * r) {
                        continue;
                    }
                    int wx = fireX + dx;
                    int wy = fireY + dy;
                    int wz = fireZ + dz;
                    String blockId = reader.getBlockId(wx, wy, wz);
                    SeatKind kind = classifySeatBlock(blockId);
                    if (kind != null) {
                        seats.add(new SeatCandidate(wx, wy, wz, kind, blockId));
                    }
                }
            }
        }
        return seats;
    }

    /**
     * Assigns gathering slots around {@code (fireX, fireY, fireZ)} for all eligible non-working colonists.
     */
    public static List<GatheringSlot> planGathering(
            ColonySite site,
            int fireX,
            int fireY,
            int fireZ,
            List<SeatCandidate> nearbySeats,
            Set<String> activelyWorkingColonistIds,
            double ringSpacing,
            int maxRings
    ) {
        List<GatheringSlot> out = new ArrayList<>();
        if (site == null) {
            return out;
        }

        List<ColonistRecord> eligible = new ArrayList<>();
        for (ColonistRecord c : site.getColonists()) {
            if (c == null) {
                continue;
            }
            // Guards stay on duty at night
            if (c.getRole() == WorkerRole.GUARD) {
                continue;
            }
            // Active workers (e.g. Builder on a lit site) keep working
            if (activelyWorkingColonistIds != null && activelyWorkingColonistIds.contains(c.getId())) {
                continue;
            }
            eligible.add(c);
        }
        if (eligible.isEmpty()) {
            return out;
        }

        // Sort available physical seats: CHAIR_OR_BENCH first, then STUMP_OR_LOG, then nearest to fire
        List<SeatCandidate> sortedSeats = new ArrayList<>();
        if (nearbySeats != null) {
            for (SeatCandidate sc : nearbySeats) {
                // Furniture inside a building stacks colonists on chairs. Homeless sleep outside, on the ground.
                if (sc != null && sc.kind() != null && sc.kind() != SeatKind.GROUND_RING
                        && !insideBuilding(site, sc.x(), sc.z())) {
                    sortedSeats.add(sc);
                }
            }
        }
        sortedSeats.sort(Comparator
                .comparingInt((SeatCandidate s) -> s.kind().getPriority())
                .thenComparingDouble(s -> s.distanceSqTo(fireX, fireZ))
                .thenComparingInt(SeatCandidate::x)
                .thenComparingInt(SeatCandidate::z));

        // Precompute concentric ground ring positions (ring 1..maxRings)
        double spacing = Math.max(1.2, ringSpacing);
        int rings = Math.max(1, maxRings);
        List<double[]> ringPoints = new ArrayList<>();
        List<Integer> ringIndices = new ArrayList<>();
        for (int ring = 1; ring <= rings; ring++) {
            double radius = ring * spacing;
            int count = Math.max(6, (int) Math.round((2.0 * Math.PI * radius) / 1.5));
            double angleOffset = (ring % 2 == 0) ? (Math.PI / count) : 0.0;
            for (int i = 0; i < count; i++) {
                double angle = angleOffset + (2.0 * Math.PI * i / count);
                double gx = (fireX + 0.5) + Math.cos(angle) * radius;
                double gz = (fireZ + 0.5) + Math.sin(angle) * radius;
                ringPoints.add(new double[]{gx, fireY, gz});
                ringIndices.add(ring);
            }
        }

        int seatIdx = 0;
        int ringIdx = 0;
        for (ColonistRecord c : eligible) {
            if (seatIdx < sortedSeats.size()) {
                SeatCandidate sc = sortedSeats.get(seatIdx++);
                double sx = sc.x() + 0.5;
                double sy = sc.y() + 0.4;
                double sz = sc.z() + 0.5;
                float yaw = yawFacing(sx, sz, fireX + 0.5, fireZ + 0.5);
                out.add(new GatheringSlot(c.getId(), sx, sy, sz, yaw, sc.kind(), 0));
            } else {
                while (ringIdx < ringPoints.size() && insideOtherBuilding(site,
                        (int) Math.floor(ringPoints.get(ringIdx)[0]),
                        (int) Math.floor(ringPoints.get(ringIdx)[2]))) {
                    ringIdx++;
                }
                if (ringIdx >= ringPoints.size()) {
                    break;
                }
                double[] pt = ringPoints.get(ringIdx);
                int rNum = ringIndices.get(ringIdx);
                ringIdx++;
                float yaw = yawFacing(pt[0], pt[2], fireX + 0.5, fireZ + 0.5);
                out.add(new GatheringSlot(c.getId(), pt[0], pt[1], pt[2], yaw, SeatKind.GROUND_RING, rNum));
            }
        }
        return out;
    }

    /** Other buildings only. The Town Hall footprint includes its front courtyard and campfire. */
    public static boolean insideOtherBuilding(ColonySite site, int x, int z) {
        if (site == null) {
            return false;
        }
        var hall = site.findTownHall().orElse(null);
        for (var b : site.getBuildings()) {
            if (b == null || b.getLevel() <= 0 || b == hall) {
                continue;
            }
            var f = b.getFootprint();
            if (x >= f.minX() && x <= f.maxX() && z >= f.minZ() && z <= f.maxZ()) {
                return true;
            }
        }
        return false;
    }

    public static boolean insideBuilding(ColonySite site, int x, int z) {
        if (site == null) {
            return false;
        }
        for (var b : site.getBuildings()) {
            if (b == null || b.getLevel() <= 0) {
                continue;
            }
            var f = b.getFootprint();
            if (x >= f.minX() && x <= f.maxX() && z >= f.minZ() && z <= f.maxZ()) {
                return true;
            }
        }
        return false;
    }

    public static float yawFacing(double fromX, double fromZ, double targetX, double targetZ) {
        return (float) Math.atan2(targetX - fromX, targetZ - fromZ);
    }
}
