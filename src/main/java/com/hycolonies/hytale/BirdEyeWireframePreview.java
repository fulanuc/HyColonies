package com.hycolonies.hytale;

import com.hypixel.hytale.math.matrix.Matrix4dUtil;
import com.hypixel.hytale.protocol.DebugShape;
import com.hypixel.hytale.protocol.packets.player.ClearDebugShapes;
import com.hypixel.hytale.protocol.packets.player.DisplayDebug;
import com.hypixel.hytale.server.core.modules.debug.DebugUtils;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import org.joml.Matrix4d;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders a live ground wireframe preview of the colony footprint using Hytale 0.8.3's
 * {@link DisplayDebug} and {@link ClearDebugShapes} packets (green when valid, red when invalid).
 */
public final class BirdEyeWireframePreview {

    /** Outer settlement boundary half-extent in blocks (15x15 footprint: -7..+7). */
    public static final int OUTER_HALF_EXTENT = 7;
    /** Inner Pioneers Camp half-extent in blocks (7x7 footprint: -3..+3). */
    public static final int CAMP_HALF_EXTENT = 3;
    /** Height of the four outer corner markers so the boundary stays readable over uneven ground. */
    public static final double CORNER_POST_HEIGHT = 2.5;
    /** Cylinder diameter in blocks for wireframe segments. */
    public static final double EDGE_THICKNESS = 0.08;
    /** Slight vertical lift above block top to prevent z-fighting with flat terrain. */
    public static final double GROUND_LIFT = 0.08;
    /** Display duration in seconds; explicitly cleared on move, confirm, cancel, or shutdown. */
    public static final float DISPLAY_DURATION_SECONDS = 3600.0f;
    public static final float DISPLAY_OPACITY = 0.9f;
    public static final byte DISPLAY_FLAGS = (byte) DebugUtils.FLAG_NO_WIREFRAME;

    public record EdgeSegment(double x1, double y1, double z1, double x2, double y2, double z2) {
        public double length() {
            double dx = x2 - x1;
            double dy = y2 - y1;
            double dz = z2 - z1;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
    }

    private BirdEyeWireframePreview() {
    }

    /** Clears all active debug wireframe shapes for this player. */
    public static void clear(PlayerRef playerRef) {
        if (playerRef == null || playerRef.getPacketHandler() == null) {
            return;
        }
        playerRef.getPacketHandler().write(new ClearDebugShapes());
    }

    /** Clears any previous preview and sends the updated colony footprint outline. */
    public static void send(PlayerRef playerRef, BirdEyePlacementSession session) {
        if (playerRef == null || playerRef.getPacketHandler() == null || session == null) {
            return;
        }
        clear(playerRef);
        List<DisplayDebug> packets;
        if (session.isBuildingPlacement()) {
            packets = buildBuildingPackets(session);
        } else {
            packets = buildPackets(
                    session.getAnchorX(),
                    session.getAnchorY(),
                    session.getAnchorZ(),
                    session.getRotationSteps(),
                    session.isValid()
            );
        }
        for (DisplayDebug packet : packets) {
            playerRef.getPacketHandler().write(packet);
        }
    }

    private static List<DisplayDebug> buildBuildingPackets(BirdEyePlacementSession session) {
        com.hycolonies.core.building.BuildingType type;
        try {
            type = com.hycolonies.core.building.BuildingType.valueOf(session.getBuildingType());
        } catch (RuntimeException e) {
            return List.of();
        }
        var bp = com.hycolonies.core.building.BlueprintRegistry.getInstance()
                .getBlueprint(type, session.getBuildingVariant())
                .orElse(com.hycolonies.core.building.BlueprintRegistry.getInstance().getDefault(type));
        if (bp == null) {
            return List.of();
        }
        Vector3fc color = session.isValid() ? DebugUtils.COLOR_LIME : DebugUtils.COLOR_RED;
        List<EdgeSegment> edges = ghostVolume(bp, session);
        List<DisplayDebug> packets = new ArrayList<>();
        for (EdgeSegment edge : edges) {
            Matrix4d matrix = buildCylinderMatrix(edge, 0.12);
            if (matrix == null) {
                continue;
            }
            packets.add(new DisplayDebug(
                    DebugShape.Cylinder,
                    Matrix4dUtil.asFloatData(matrix),
                    color,
                    DISPLAY_DURATION_SECONDS,
                    DISPLAY_FLAGS,
                    null,
                    0.35f,
                    null
            ));
        }
        return packets;
    }



    /** 3D wire volume: footprint rectangle at the floor, the same rectangle at the roof, and vertical corner posts. */
    static List<EdgeSegment> ghostVolume(com.hycolonies.core.building.BuildingBlueprint bp, BirdEyePlacementSession session) {
        List<EdgeSegment> edges = new ArrayList<>();
        var blocks = bp.transformedBlocks(1, session.getRotationSteps(), session.isBuildingMirrored());
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        for (var b : blocks) {
            if (b.material() == null || b.material() == com.hycolonies.core.building.BlueprintMaterial.AIR) {
                continue;
            }
            minX = Math.min(minX, b.dx());
            maxX = Math.max(maxX, b.dx());
            minZ = Math.min(minZ, b.dz());
            maxZ = Math.max(maxZ, b.dz());
            minY = Math.min(minY, b.dy());
            maxY = Math.max(maxY, b.dy());
        }
        if (minX == Integer.MAX_VALUE) {
            return ghostColumns(bp, session);
        }
        double x0 = session.getAnchorX() + minX;
        double x1 = session.getAnchorX() + maxX + 1.0;
        double z0 = session.getAnchorZ() + minZ;
        double z1 = session.getAnchorZ() + maxZ + 1.0;
        double y0 = session.getAnchorY() + minY + GROUND_LIFT;
        double y1 = session.getAnchorY() + maxY + 1.0;
        addRectangle(edges, x0, x1, z0, z1, y0);
        addRectangle(edges, x0, x1, z0, z1, y1);
        edges.add(new EdgeSegment(x0, y0, z0, x0, y1, z0));
        edges.add(new EdgeSegment(x1, y0, z0, x1, y1, z0));
        edges.add(new EdgeSegment(x0, y0, z1, x0, y1, z1));
        edges.add(new EdgeSegment(x1, y0, z1, x1, y1, z1));
        for (EdgeSegment column : ghostColumns(bp, session)) {
            if (edges.size() >= GHOST_LIMIT) {
                break;
            }
            edges.add(column);
        }
        return edges;
    }

    static final int GHOST_LIMIT = 160;

    /** Vertical columns of the outer shell and the roof, capped so the preview stays cheap. */
    static List<EdgeSegment> ghostColumns(com.hycolonies.core.building.BuildingBlueprint bp, BirdEyePlacementSession session) {
        var blocks = bp.transformedBlocks(1, session.getRotationSteps(), session.isBuildingMirrored());
        java.util.Set<Long> solid = new java.util.HashSet<>();
        for (var b : blocks) {
            if (b.material() != null && b.material() != com.hycolonies.core.building.BlueprintMaterial.AIR) {
                solid.add(pack(b.dx(), b.dy(), b.dz()));
            }
        }
        java.util.Map<Long, int[]> columns = new java.util.LinkedHashMap<>();
        for (var b : blocks) {
            if (b.material() == null || b.material() == com.hycolonies.core.building.BlueprintMaterial.AIR) {
                continue;
            }
            boolean roof = b.material().name().startsWith("ROOF");
            boolean edge = !solid.contains(pack(b.dx() + 1, b.dy(), b.dz()))
                    || !solid.contains(pack(b.dx() - 1, b.dy(), b.dz()))
                    || !solid.contains(pack(b.dx(), b.dy(), b.dz() + 1))
                    || !solid.contains(pack(b.dx(), b.dy(), b.dz() - 1));
            if (!roof && !edge) {
                continue;
            }
            long key = (((long) b.dx()) << 32) ^ (b.dz() & 0xffffffffL);
            int[] span = columns.get(key);
            if (span == null) {
                columns.put(key, new int[]{b.dx(), b.dz(), b.dy(), b.dy()});
            } else {
                span[2] = Math.min(span[2], b.dy());
                span[3] = Math.max(span[3], b.dy());
            }
        }
        List<EdgeSegment> edges = new ArrayList<>();
        int step = Math.max(1, (columns.size() + GHOST_LIMIT - 1) / GHOST_LIMIT);
        int i = 0;
        for (int[] span : columns.values()) {
            if (i++ % step != 0) {
                continue;
            }
            double x = session.getAnchorX() + span[0] + 0.5;
            double z = session.getAnchorZ() + span[1] + 0.5;
            double y0 = session.getAnchorY() + span[2];
            double y1 = session.getAnchorY() + span[3] + 1.0;
            edges.add(new EdgeSegment(x, y0, z, x, y1, z));
            if (edges.size() >= GHOST_LIMIT) {
                break;
            }
        }
        return edges;
    }

    private static long pack(int x, int y, int z) {
        return (((long) (x + 512)) << 42) | (((long) (y + 512)) << 21) | (long) (z + 512);
    }

    /** Pure packet factory for unit tests and live sending. */
    public static List<DisplayDebug> buildPackets(
            int anchorX,
            int anchorY,
            int anchorZ,
            int rotationSteps,
            boolean valid
    ) {
        Vector3fc color = valid ? DebugUtils.COLOR_LIME : DebugUtils.COLOR_RED;
        List<EdgeSegment> edges = buildFootprintEdges(anchorX, anchorY, anchorZ, rotationSteps);
        List<DisplayDebug> packets = new ArrayList<>(edges.size());
        for (EdgeSegment edge : edges) {
            Matrix4d matrix = buildCylinderMatrix(edge, EDGE_THICKNESS);
            if (matrix == null) {
                continue;
            }
            packets.add(new DisplayDebug(
                    DebugShape.Cylinder,
                    Matrix4dUtil.asFloatData(matrix),
                    color,
                    DISPLAY_DURATION_SECONDS,
                    DISPLAY_FLAGS,
                    null,
                    DISPLAY_OPACITY,
                    null
            ));
        }
        return packets;
    }

    /**
     * Builds the ground outline segments for the colony:
     * 4 outer 15x15 edges + 4 corner vertical posts + 4 inner 7x7 Pioneers Camp edges
     * + 1 front-facing orientation bar aligned with {@code rotationSteps}.
     */
    public static List<EdgeSegment> buildFootprintEdges(
            int anchorX,
            int anchorY,
            int anchorZ,
            int rotationSteps
    ) {
        List<EdgeSegment> edges = new ArrayList<>(13);
        double y = anchorY + 1.0 + GROUND_LIFT;

        // Outer settlement footprint (15x15)
        double oMinX = anchorX - OUTER_HALF_EXTENT;
        double oMaxX = anchorX + OUTER_HALF_EXTENT + 1.0;
        double oMinZ = anchorZ - OUTER_HALF_EXTENT;
        double oMaxZ = anchorZ + OUTER_HALF_EXTENT + 1.0;
        addRectangle(edges, oMinX, oMaxX, oMinZ, oMaxZ, y);

        // Four corner vertical posts
        double postTop = y + CORNER_POST_HEIGHT;
        edges.add(new EdgeSegment(oMinX, y, oMinZ, oMinX, postTop, oMinZ));
        edges.add(new EdgeSegment(oMaxX, y, oMinZ, oMaxX, postTop, oMinZ));
        edges.add(new EdgeSegment(oMinX, y, oMaxZ, oMinX, postTop, oMaxZ));
        edges.add(new EdgeSegment(oMaxX, y, oMaxZ, oMaxX, postTop, oMaxZ));

        // Inner Pioneers Camp core (7x7)
        double cMinX = anchorX - CAMP_HALF_EXTENT;
        double cMaxX = anchorX + CAMP_HALF_EXTENT + 1.0;
        double cMinZ = anchorZ - CAMP_HALF_EXTENT;
        double cMaxZ = anchorZ + CAMP_HALF_EXTENT + 1.0;
        addRectangle(edges, cMinX, cMaxX, cMinZ, cMaxZ, y);

        // Front-facing orientation bar outside the rotated front edge
        int normRot = Math.floorMod(rotationSteps, 4);
        double centerX = anchorX + 0.5;
        double centerZ = anchorZ + 0.5;
        double markerHalf = 2.0;
        double markerGap = 1.0;
        switch (normRot) {
            case 0 -> edges.add(new EdgeSegment(
                    centerX - markerHalf, y, oMinZ - markerGap,
                    centerX + markerHalf, y, oMinZ - markerGap
            )); // North (-Z)
            case 1 -> edges.add(new EdgeSegment(
                    oMaxX + markerGap, y, centerZ - markerHalf,
                    oMaxX + markerGap, y, centerZ + markerHalf
            )); // East (+X)
            case 2 -> edges.add(new EdgeSegment(
                    centerX - markerHalf, y, oMaxZ + markerGap,
                    centerX + markerHalf, y, oMaxZ + markerGap
            )); // South (+Z)
            default -> edges.add(new EdgeSegment(
                    oMinX - markerGap, y, centerZ - markerHalf,
                    oMinX - markerGap, y, centerZ + markerHalf
            )); // West (-X)
        }

        return edges;
    }

    private static void addRectangle(
            List<EdgeSegment> out,
            double minX,
            double maxX,
            double minZ,
            double maxZ,
            double y
    ) {
        out.add(new EdgeSegment(minX, y, minZ, maxX, y, minZ));
        out.add(new EdgeSegment(maxX, y, minZ, maxX, y, maxZ));
        out.add(new EdgeSegment(maxX, y, maxZ, minX, y, maxZ));
        out.add(new EdgeSegment(minX, y, maxZ, minX, y, minZ));
    }

    /**
     * Builds the transform matrix that stretches Hytale's unit Y-axis cylinder between the two endpoints.
     */
    public static Matrix4d buildCylinderMatrix(EdgeSegment segment, double thickness) {
        double dx = segment.x2() - segment.x1();
        double dy = segment.y2() - segment.y1();
        double dz = segment.z2() - segment.z1();
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-6) {
            return null;
        }
        double mx = (segment.x1() + segment.x2()) * 0.5;
        double my = (segment.y1() + segment.y2()) * 0.5;
        double mz = (segment.z1() + segment.z2()) * 0.5;

        Matrix4d m = new Matrix4d().translation(mx, my, mz);
        if (Math.abs(dx) >= Math.abs(dy) && Math.abs(dx) >= Math.abs(dz)) {
            m.rotateZ(Math.PI / 2.0);
        } else if (Math.abs(dz) >= Math.abs(dy) && Math.abs(dz) >= Math.abs(dx)) {
            m.rotateX(Math.PI / 2.0);
        }
        m.scale(thickness, len, thickness);
        return m;
    }
}
