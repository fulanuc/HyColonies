package com.hycolonies.hytale.preview;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.building.BlockFacing;
import com.hycolonies.core.building.BlueprintBlock;
import com.hycolonies.core.building.BlueprintGreedyMesher;
import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.FootprintBox;
import com.hycolonies.hytale.BirdEyeWireframePreview;
import com.hypixel.hytale.math.matrix.Matrix4dUtil;
import com.hypixel.hytale.protocol.DebugShape;
import com.hypixel.hytale.protocol.packets.player.ClearDebugShapes;
import com.hypixel.hytale.protocol.packets.player.DisplayDebug;
import com.hypixel.hytale.server.core.modules.debug.DebugUtils;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import org.joml.Matrix4d;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.List;

/**
 * Hytale 0.8.3 server-side full-structure hologram preview renderer built on {@link DisplayDebug}.
 *
 * <p>Uses 3D greedy meshing ({@link BlueprintGreedyMesher}) to merge each building's final
 * level-4 blueprint blocks into compact translucent {@link DebugShape#Cube} prisms colored by
 * architectural material, paired with ground footprint borders and a floating {@link DebugShape#Text}
 * label. Throttled to {@link #MAX_PACKETS_PER_PLAYER} shapes per player.</p>
 */
public final class DisplayDebugBuildingPreviewRenderer implements BuildingPreviewRenderer {

    public static final int MAX_PACKETS_PER_PLAYER = 320;
    public static final float ACTIVE_DURATION_SECONDS = 3600.0f;
    public static final float DEFAULT_FLASH_SECONDS = 5.0f;
    public static final float HOLOGRAM_OPACITY = 0.36f;
    public static final float NEIGHBOUR_OPACITY = 0.28f;
    public static final float BORDER_OPACITY = 0.82f;
    public static final double BORDER_THICKNESS = 0.06;

    private static final Vector3fc COLOR_STONE = new Vector3f(0.68f, 0.74f, 0.82f);
    private static final Vector3fc COLOR_WOOD = new Vector3f(0.82f, 0.64f, 0.42f);
    private static final Vector3fc COLOR_LOG = new Vector3f(0.55f, 0.38f, 0.22f);
    private static final Vector3fc COLOR_ROOF = new Vector3f(0.76f, 0.36f, 0.28f);
    private static final Vector3fc COLOR_FARMLAND = new Vector3f(0.36f, 0.74f, 0.38f);
    private static final Vector3fc COLOR_LANTERN = new Vector3f(1.0f, 0.88f, 0.35f);
    private static final Vector3fc COLOR_ACCENT = new Vector3f(0.45f, 0.82f, 0.95f);
    private static final Vector3fc COLOR_GLASS = new Vector3f(0.72f, 0.92f, 1.0f);
    private static final Vector3fc COLOR_ROOF_SLATE = new Vector3f(0.44f, 0.48f, 0.56f);
    private static final Vector3fc COLOR_HAY = new Vector3f(0.92f, 0.80f, 0.34f);
    private static final Vector3fc COLOR_FLOWER = new Vector3f(0.95f, 0.48f, 0.68f);
    private static final Vector3fc COLOR_LEAVES = new Vector3f(0.24f, 0.62f, 0.28f);
    private static final Vector3fc COLOR_PLASTER = new Vector3f(0.93f, 0.90f, 0.82f);
    private static final Vector3fc COLOR_INVALID = new Vector3f(0.95f, 0.22f, 0.22f);
    private static final Vector3fc COLOR_VALID_BORDER = DebugUtils.COLOR_LIME;
    private static final Vector3fc COLOR_NEIGHBOUR_BORDER = new Vector3f(0.35f, 0.78f, 1.0f);
    private static final Vector3fc COLOR_WARN_BORDER = new Vector3f(1.0f, 0.55f, 0.15f);

    @Override
    public void renderPlacementPreview(
            PlayerRef playerRef,
            ColonySite site,
            BuildingBlueprint placingBlueprint,
            int anchorX,
            int anchorY,
            int anchorZ,
            int rotationSteps,
            boolean mirrored,
            boolean valid,
            List<ColonyBuilding> nearbyBuildings
    ) {
        if (playerRef == null || playerRef.getPacketHandler() == null || placingBlueprint == null) {
            return;
        }
        clear(playerRef);
        List<DisplayDebug> packets = buildPlacementPackets(
                placingBlueprint, anchorX, anchorY, anchorZ, rotationSteps, mirrored, valid, nearbyBuildings
        );
        sendAll(playerRef, packets);
    }

    @Override
    public void renderPlanningMode(
            PlayerRef playerRef,
            ColonySite site,
            List<ColonyBuilding> nearbyBuildings
    ) {
        if (playerRef == null || playerRef.getPacketHandler() == null) {
            return;
        }
        clear(playerRef);
        if (nearbyBuildings == null || nearbyBuildings.isEmpty()) {
            return;
        }
        List<DisplayDebug> packets = buildPlanningPackets(nearbyBuildings, colonyBorderColor(site));
        sendAll(playerRef, packets);
    }

    @Override
    public void flashReservedAreaPreview(
            PlayerRef playerRef,
            ColonyBuilding building,
            float durationSeconds
    ) {
        if (playerRef == null || playerRef.getPacketHandler() == null || building == null) {
            return;
        }
        float safeDuration = durationSeconds > 0.5f ? durationSeconds : DEFAULT_FLASH_SECONDS;
        List<DisplayDebug> packets = buildFlashPackets(building, safeDuration);
        sendAll(playerRef, packets);
    }

    @Override
    public void clear(PlayerRef playerRef) {
        if (playerRef == null || playerRef.getPacketHandler() == null) {
            return;
        }
        playerRef.getPacketHandler().write(new ClearDebugShapes());
    }

    // ------------------------------------------------------------------ pure packet factories (unit-testable)

    public static List<DisplayDebug> buildPlacementPackets(
            BuildingBlueprint placingBlueprint,
            int anchorX,
            int anchorY,
            int anchorZ,
            int rotationSteps,
            boolean mirrored,
            boolean valid,
            List<ColonyBuilding> nearbyBuildings
    ) {
        List<DisplayDebug> out = new ArrayList<>();
        // 1. Primary building being placed — always rendered at FINAL level 4 so player sees full space
        appendStructurePackets(
                out,
                placingBlueprint,
                anchorX, anchorY, anchorZ,
                rotationSteps, mirrored,
                ACTIVE_DURATION_SECONDS,
                (byte) DebugUtils.FLAG_NO_WIREFRAME,
                HOLOGRAM_OPACITY,
                valid ? null : COLOR_INVALID,
                valid ? COLOR_VALID_BORDER : COLOR_INVALID,
                placingBlueprint.getBuildingType().getDisplayName() + " (Final Nv 4)",
                MAX_PACKETS_PER_PLAYER
        );

        // 2. Nearby existing buildings rendered at their FINAL level 4
        if (nearbyBuildings != null) {
            BlueprintRegistry bpReg = BlueprintRegistry.getInstance();
            for (ColonyBuilding b : nearbyBuildings) {
                if (b == null || out.size() >= MAX_PACKETS_PER_PLAYER) {
                    break;
                }
                BuildingBlueprint bp = bpReg.getBlueprint(b.getType(), b.getVariantId())
                        .orElse(bpReg.getDefault(b.getType()));
                appendStructurePackets(
                        out,
                        bp,
                        b.getAnchorX(), b.getAnchorY(), b.getAnchorZ(),
                        b.getRotationSteps(), b.isMirrored(),
                        ACTIVE_DURATION_SECONDS,
                        (byte) DebugUtils.FLAG_NO_WIREFRAME,
                        NEIGHBOUR_OPACITY,
                        null,
                        COLOR_NEIGHBOUR_BORDER,
                        b.getType().getDisplayName() + " Nv " + b.getLevel() + "->4",
                        MAX_PACKETS_PER_PLAYER
                );
            }
        }
        return out;
    }

    /** Border colour of the planning preview: the colony flag colour, or the default blue. */
    static Vector3fc colonyBorderColor(ColonySite site) {
        if (site == null) {
            return COLOR_NEIGHBOUR_BORDER;
        }
        try {
            var c = com.hycolonies.core.flag.FlagService.flagOf(site).getColor();
            return new Vector3f(c.red() / 255.0f, c.green() / 255.0f, c.blue() / 255.0f);
        } catch (RuntimeException e) {
            return COLOR_NEIGHBOUR_BORDER;
        }
    }

    public static List<DisplayDebug> buildPlanningPackets(List<ColonyBuilding> nearbyBuildings) {
        return buildPlanningPackets(nearbyBuildings, COLOR_NEIGHBOUR_BORDER);
    }

    public static List<DisplayDebug> buildPlanningPackets(List<ColonyBuilding> nearbyBuildings, Vector3fc borderColor) {
        List<DisplayDebug> out = new ArrayList<>();
        if (nearbyBuildings == null) {
            return out;
        }
        BlueprintRegistry bpReg = BlueprintRegistry.getInstance();
        for (ColonyBuilding b : nearbyBuildings) {
            if (b == null || out.size() >= MAX_PACKETS_PER_PLAYER) {
                break;
            }
            BuildingBlueprint bp = bpReg.getBlueprint(b.getType(), b.getVariantId())
                    .orElse(bpReg.getDefault(b.getType()));
            appendStructurePackets(
                    out,
                    bp,
                    b.getAnchorX(), b.getAnchorY(), b.getAnchorZ(),
                    b.getRotationSteps(), b.isMirrored(),
                    ACTIVE_DURATION_SECONDS,
                    (byte) DebugUtils.FLAG_NO_WIREFRAME,
                    NEIGHBOUR_OPACITY,
                    null,
                    borderColor,
                    b.getType().getDisplayName() + " (Final Nv 4)",
                    MAX_PACKETS_PER_PLAYER
            );
        }
        return out;
    }

    public static List<DisplayDebug> buildFlashPackets(ColonyBuilding building, float durationSeconds) {
        List<DisplayDebug> out = new ArrayList<>();
        BlueprintRegistry bpReg = BlueprintRegistry.getInstance();
        BuildingBlueprint bp = bpReg.getBlueprint(building.getType(), building.getVariantId())
                .orElse(bpReg.getDefault(building.getType()));
        byte flags = (byte) (DebugUtils.FLAG_FADE | DebugUtils.FLAG_NO_WIREFRAME);
        appendStructurePackets(
                out,
                bp,
                building.getAnchorX(), building.getAnchorY(), building.getAnchorZ(),
                building.getRotationSteps(), building.isMirrored(),
                durationSeconds,
                flags,
                HOLOGRAM_OPACITY,
                COLOR_WARN_BORDER,
                COLOR_WARN_BORDER,
                "Área reservada: " + building.getType().getDisplayName() + " (Nv 4)",
                MAX_PACKETS_PER_PLAYER
        );
        return out;
    }

    private static void appendStructurePackets(
            List<DisplayDebug> out,
            BuildingBlueprint blueprint,
            int anchorX,
            int anchorY,
            int anchorZ,
            int rotationSteps,
            boolean mirrored,
            float durationSeconds,
            byte flags,
            float opacity,
            Vector3fc overrideColor,
            Vector3fc borderColor,
            String labelText,
            int packetBudget
    ) {
        if (out.size() >= packetBudget) {
            return;
        }
        // Full final-level (level 4) blocks merged via 3D greedy mesher
        List<BlueprintBlock> finalBlocks = blueprint.transformedBlocks(
                BuildingType.MAX_LEVEL, rotationSteps, mirrored);
        List<BlueprintGreedyMesher.MergedBox> boxes = BlueprintGreedyMesher.merge(finalBlocks);

        // Ground footprint rectangle (4 cylinder edges) + floating label
        FootprintBox fp = blueprint.footprintBounds(anchorX, anchorY, anchorZ, rotationSteps);
        double yGround = anchorY + 0.08;
        double minX = fp.minX();
        double maxX = fp.maxX() + 1.0;
        double minZ = fp.minZ();
        double maxZ = fp.maxZ() + 1.0;

        addEdge(out, minX, yGround, minZ, maxX, yGround, minZ, borderColor, durationSeconds, flags, packetBudget);
        addEdge(out, maxX, yGround, minZ, maxX, yGround, maxZ, borderColor, durationSeconds, flags, packetBudget);
        addEdge(out, maxX, yGround, maxZ, minX, yGround, maxZ, borderColor, durationSeconds, flags, packetBudget);
        addEdge(out, minX, yGround, maxZ, minX, yGround, minZ, borderColor, durationSeconds, flags, packetBudget);

        // Merged translucent hologram cubes for every level-4 block
        for (BlueprintGreedyMesher.MergedBox box : boxes) {
            if (out.size() >= packetBudget) {
                break;
            }
            Vector3fc col = overrideColor != null ? overrideColor : shadeForFacing(colorForMaterial(box.material()), box.facing());
            double cx = anchorX + (box.minX() + box.maxX() + 1) * 0.5;
            double cy = anchorY + (box.minY() + box.maxY() + 1) * 0.5;
            double cz = anchorZ + (box.minZ() + box.maxZ() + 1) * 0.5;
            double sx = Math.max(0.1, box.sizeX());
            double sy = Math.max(0.1, box.sizeY());
            double sz = Math.max(0.1, box.sizeZ());
            out.add(cubePacket(cx, cy, cz, sx, sy, sz, col, opacity, durationSeconds, flags));
        }

        // Floating label packet
        if (labelText != null && !labelText.isBlank() && out.size() < packetBudget) {
            double labelY = anchorY + blueprint.getMaxHeight() + 1.2;
            Matrix4d lm = new Matrix4d().translation(anchorX + 0.5, labelY, anchorZ + 0.5);
            DisplayDebug txt = new DisplayDebug();
            txt.shape = DebugShape.Text;
            txt.matrix = lm.get(new float[16]);
            txt.color = borderColor;
            txt.time = durationSeconds;
            txt.flags = flags;
            txt.opacity = 1.0f;
            txt.text = labelText;
            out.add(txt);
        }
    }

    private static void addEdge(
            List<DisplayDebug> out,
            double x1, double y1, double z1,
            double x2, double y2, double z2,
            Vector3fc color,
            float durationSeconds,
            byte flags,
            int packetBudget
    ) {
        if (out.size() >= packetBudget) {
            return;
        }
        double cx = (x1 + x2) * 0.5;
        double cy = (y1 + y2) * 0.5;
        double cz = (z1 + z2) * 0.5;
        double sx = Math.max(0.08, Math.abs(x2 - x1));
        double sz = Math.max(0.08, Math.abs(z2 - z1));
        out.add(cubePacket(cx, cy, cz, sx, 0.08, sz, color, 0.85f, durationSeconds, flags));
    }

    private static DisplayDebug cubePacket(
            double cx, double cy, double cz,
            double sx, double sy, double sz,
            Vector3fc color,
            float opacity,
            float durationSeconds,
            byte flags
    ) {
        Matrix4d m = new Matrix4d()
                .translation(cx, cy, cz)
                .scale(sx, sy, sz);
        DisplayDebug pkt = new DisplayDebug();
        pkt.shape = DebugShape.Cube;
        pkt.matrix = m.get(new float[16]);
        pkt.color = color;
        pkt.time = durationSeconds;
        pkt.flags = flags;
        pkt.opacity = opacity;
        return pkt;
    }

    private static void sendAll(PlayerRef playerRef, List<DisplayDebug> packets) {
        if (playerRef == null || playerRef.getPacketHandler() == null) {
            return;
        }
        playerRef.getPacketHandler().write(new ClearDebugShapes());
        if (packets == null) {
            return;
        }
        for (DisplayDebug pkt : packets) {
            if (pkt != null) {
                playerRef.getPacketHandler().write(pkt);
            }
        }
    }

    /**
     * Hologram hint for roof slope facing: pieces that descend toward north/west are drawn slightly
     * darker, south/east slightly lighter, so opposite slopes of a roof read as different shades.
     * Blocks without a facing keep their material colour.
     */
    static Vector3fc shadeForFacing(Vector3fc base, BlockFacing facing) {
        if (base == null || facing == null) {
            return base;
        }
        float f = switch (facing) {
            case NORTH -> 0.72f;
            case WEST -> 0.86f;
            case EAST -> 1.0f;
            case SOUTH -> 1.12f;
            default -> 1.0f;
        };
        return new Vector3f(Math.min(1f, base.x() * f), Math.min(1f, base.y() * f), Math.min(1f, base.z() * f));
    }

    private static Vector3fc colorForMaterial(BlueprintMaterial mat) {
        if (mat == null) {
            return new Vector3f(0.75f, 0.75f, 0.75f);
        }
        return switch (mat) {
            case STONE_FLOOR, STONE_WALL, PATH -> COLOR_STONE;
            case WOOD_PLANK, FENCE, CRATE, CHEST -> COLOR_WOOD;
            case WOOD_LOG -> COLOR_LOG;
            case ROOF, ROOF_STEEP, ROOF_SHALLOW, ROOF_FLAT -> COLOR_ROOF;
            case ROOF_SLATE, ROOF_SLATE_STEEP, ROOF_SLATE_SHALLOW, ROOF_SLATE_FLAT -> COLOR_ROOF_SLATE;
            case GLASS -> COLOR_GLASS;
            case HAY_BALE -> COLOR_HAY;
            case FLOWER_BED -> COLOR_FLOWER;
            case LEAVES -> COLOR_LEAVES;
            case FARMLAND -> COLOR_FARMLAND;
            case LANTERN, CAMPFIRE -> COLOR_LANTERN;
            case ORE_BLOCK -> COLOR_ACCENT;
            case AIR -> new Vector3f(0.0f, 0.0f, 0.0f);
            case BANNER -> COLOR_ACCENT;
            case PLASTER -> COLOR_PLASTER;
            case DOOR -> COLOR_WOOD;
            case BED_CRUDE, BED, TABLE, CHAIR, STOOL, SHELF, BOOKCASE, BARREL, WARDROBE,
                 BUILDER_BENCH, WORKBENCH, SAW_BENCH, FARM_BENCH, COUNTER, TAVERN_BENCH, MUG -> COLOR_WOOD;
            case MAP, RUG -> COLOR_ACCENT;
            case CANDLE -> COLOR_LANTERN;
            case PLANTER -> COLOR_FLOWER;
            case STAIRS_STONE, SLAB_STONE -> COLOR_STONE;
            case STAIRS_WOOD -> COLOR_WOOD;
            case SIGN -> COLOR_WOOD;
            case PLASTER_TIMBER -> COLOR_PLASTER;
            case WOOD_BEAM, WOOD_BRANCH, WOOD_HALF -> COLOR_WOOD;
            case ROOF_HOLLOW -> COLOR_ROOF;
            case STONE_WALL_THIN, STONE_BRICK_MOSSY, STONE_COBBLE_MOSSY -> COLOR_STONE;
            case VINE_WALL, VINE_HANG, MOSS_RUG, BUSH, FERN, GRASS_TALL -> COLOR_LEAVES;
            case WALL_LANTERN, LANTERN_CEILING -> COLOR_LANTERN;
            case WINDOW_TAVERN -> COLOR_GLASS;
            case ROOF_REDWOOD, ROOF_REDWOOD_STEEP, ROOF_REDWOOD_HOLLOW -> COLOR_ROOF;
            case BEAM_GOLDENWOOD, FENCE_GOLDENWOOD -> COLOR_WOOD;
            case PILLAR_STONE_BASE, PILLAR_STONE_MIDDLE, STONE_BRICK_WALL, SANDSTONE_RED_WALL,
                 RUNIC_TEAL_BRICK, RUNIC_TEAL_HALF, STAIRS_RUNIC_TEAL, IRON_BARS, GRAVEL, GRAVEL_MOSSY -> COLOR_STONE;
            case FLOWER_RED, FLOWER_BLUE, FLOWER_YELLOW -> COLOR_FLOWER;
        };
    }
}
