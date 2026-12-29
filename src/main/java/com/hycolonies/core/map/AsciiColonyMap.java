package com.hycolonies.core.map;

import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.WorkerRole;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Text "Planta da cidade": a top-down ASCII plan of the colony.
 * Upper-case letters are built buildings, lower-case letters are reserved areas not built yet
 * (level 0); the digit in the middle of a building is its current level. Roads are '='.
 */
public final class AsciiColonyMap {

    /** Answers whether the ground at (x, z) is a road surface. */
    public interface RoadSampler {
        boolean isRoad(int x, int z);
    }

    public static final int DEFAULT_MAX_WIDTH = 61;
    public static final int DEFAULT_MAX_HEIGHT = 31;

    private AsciiColonyMap() {
    }

    public static String render(ColonyMapSnapshot snap, RoadSampler roads) {
        return render(snap, roads, DEFAULT_MAX_WIDTH, DEFAULT_MAX_HEIGHT);
    }

    public static String render(ColonyMapSnapshot snap, RoadSampler roads, int maxWidth, int maxHeight) {
        int minX = snap.getAreaMinX();
        int maxX = snap.getAreaMaxX();
        int minZ = snap.getAreaMinZ();
        int maxZ = snap.getAreaMaxZ();
        for (ColonyMapSnapshot.ColonistView c : snap.getColonists()) {
            minX = Math.min(minX, (int) Math.floor(c.x()) - 2);
            maxX = Math.max(maxX, (int) Math.floor(c.x()) + 2);
            minZ = Math.min(minZ, (int) Math.floor(c.z()) - 2);
            maxZ = Math.max(maxZ, (int) Math.floor(c.z()) + 2);
        }
        int spanX = maxX - minX + 1;
        int spanZ = maxZ - minZ + 1;
        int scale = 1;
        while ((spanX + scale - 1) / scale > maxWidth || (spanZ + scale - 1) / scale > maxHeight) {
            scale++;
        }
        int cols = (spanX + scale - 1) / scale;
        int rows = (spanZ + scale - 1) / scale;
        char[][] grid = new char[rows][cols];
        boolean[][] roadCell = new boolean[rows][cols];

        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                grid[r][c] = '.';
                if (roads != null) {
                    boolean road = false;
                    outer:
                    for (int dz = 0; dz < scale; dz++) {
                        for (int dx = 0; dx < scale; dx++) {
                            int wx = minX + c * scale + dx;
                            int wz = minZ + r * scale + dz;
                            if (wx <= maxX && wz <= maxZ && roads.isRoad(wx, wz)) {
                                road = true;
                                break outer;
                            }
                        }
                    }
                    if (road) {
                        grid[r][c] = '=';
                        roadCell[r][c] = true;
                    }
                }
            }
        }

        // Colony area border (permission area), drawn only on empty cells.
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int wx0 = minX + c * scale;
                int wz0 = minZ + r * scale;
                int wx1 = wx0 + scale - 1;
                int wz1 = wz0 + scale - 1;
                boolean onX = (snap.getAreaMinX() >= wx0 && snap.getAreaMinX() <= wx1)
                        || (snap.getAreaMaxX() >= wx0 && snap.getAreaMaxX() <= wx1);
                boolean onZ = (snap.getAreaMinZ() >= wz0 && snap.getAreaMinZ() <= wz1)
                        || (snap.getAreaMaxZ() >= wz0 && snap.getAreaMaxZ() <= wz1);
                boolean inZ = wz1 >= snap.getAreaMinZ() && wz0 <= snap.getAreaMaxZ();
                boolean inX = wx1 >= snap.getAreaMinX() && wx0 <= snap.getAreaMaxX();
                if (grid[r][c] == '.' && ((onX && inZ) || (onZ && inX))) {
                    grid[r][c] = ':';
                }
            }
        }

        for (ColonyMapSnapshot.BuildingView b : snap.getBuildings()) {
            char sym = ColonyMapSnapshot.symbolFor(b.type());
            if (!b.built()) {
                sym = Character.toLowerCase(sym);
            }
            for (int wz = b.minZ(); wz <= b.maxZ(); wz++) {
                for (int wx = b.minX(); wx <= b.maxX(); wx++) {
                    int c = (wx - minX) / scale;
                    int r = (wz - minZ) / scale;
                    if (r >= 0 && r < rows && c >= 0 && c < cols) {
                        grid[r][c] = sym;
                    }
                }
            }
        }
        for (ColonyMapSnapshot.BuildingView b : snap.getBuildings()) {
            int c = (b.centerX() - minX) / scale;
            int r = (b.centerZ() - minZ) / scale;
            if (r >= 0 && r < rows && c >= 0 && c < cols) {
                grid[r][c] = (char) ('0' + Math.max(0, Math.min(9, b.level())));
            }
        }
        int cc = (snap.getCenterX() - minX) / scale;
        int cr = (snap.getCenterZ() - minZ) / scale;
        if (snap.buildingAt(snap.getCenterX(), snap.getCenterZ()) == null && cr >= 0 && cr < rows && cc >= 0 && cc < cols) {
            grid[cr][cc] = '+';
        }
        for (ColonyMapSnapshot.ColonistView col : snap.getColonists()) {
            int c = ((int) Math.floor(col.x()) - minX) / scale;
            int r = ((int) Math.floor(col.z()) - minZ) / scale;
            if (r < 0 || r >= rows || c < 0 || c >= cols) {
                continue;
            }
            ColonyMapSnapshot.BuildingView inside = snap.buildingAt((int) Math.floor(col.x()), (int) Math.floor(col.z()));
            if (inside != null) {
                continue; // inside a building: listed in the legend instead of overwriting it
            }
            grid[r][c] = grid[r][c] == '*' ? 'x' : '*';
        }

        StringBuilder sb = new StringBuilder();
        sb.append("[HyColonies] Planta de ").append(snap.getColonyName()).append(" (").append(snap.getColonyId()).append(")")
                .append(" | centro ").append(snap.getCenterX()).append(',').append(snap.getCenterY()).append(',')
                .append(snap.getCenterZ()).append(" | escala 1 caractere = ").append(scale).append('x').append(scale)
                .append(" blocos | norte = topo (-Z)");
        sb.append("\n    ");
        for (int c = 0; c < cols; c++) {
            sb.append(c % 10 == 0 ? '|' : ' ');
        }
        for (int r = 0; r < rows; r++) {
            sb.append('\n').append(String.format("%3d ", minZ + r * scale));
            sb.append(grid[r]);
        }
        sb.append("\nLegenda: P Prefeitura, C Casa, B Cabana do Construtor, F Fazenda, M Madeireira, A Armazém,")
                .append(" E Cabana do Entregador | MAIUSCULA = construido, minuscula = área reservada (Nv 0)")
                .append(" | digito = nível atual | = estrada | : limite da área da colônia | + centro");
        Map<WorkerRole, Integer> roleCounts = new LinkedHashMap<>();
        int insideCount = 0;
        for (ColonyMapSnapshot.ColonistView col : snap.getColonists()) {
            roleCounts.merge(col.role(), 1, Integer::sum);
            if (snap.buildingAt((int) Math.floor(col.x()), (int) Math.floor(col.z())) != null) {
                insideCount++;
            }
        }
        sb.append("\nColonos (").append(snap.getColonists().size()).append("): ");
        if (roleCounts.isEmpty()) {
            sb.append("nenhum");
        } else {
            boolean first = true;
            for (Map.Entry<WorkerRole, Integer> e : roleCounts.entrySet()) {
                if (!first) {
                    sb.append(", ");
                }
                first = false;
                sb.append(ColonyMapSnapshot.symbolFor(e.getKey())).append('=')
                        .append(e.getKey() == null ? "Colono" : ColonistRecord.roleDisplayName(e.getKey()))
                        .append(' ').append(e.getValue());
            }
            sb.append(" | * colono, x = varios colonos no mesmo ponto");
            if (insideCount > 0) {
                sb.append(" | ").append(insideCount).append(" dentro de prédios");
            }
        }
        sb.append("\nPredios (").append(snap.getBuildings().size()).append("):");
        Set<BuildingType> seen = new LinkedHashSet<>();
        for (ColonyMapSnapshot.BuildingView b : snap.getBuildings()) {
            seen.add(b.type());
            sb.append("\n ").append(b.index()).append(". ").append(b.name()).append(" [").append(b.id()).append("] Nv ")
                    .append(b.level()).append('/').append(Math.max(b.level(), b.targetLevel()))
                    .append(" | ").append(b.state()).append(" | área ")
                    .append(b.maxX() - b.minX() + 1).append('x').append(b.maxZ() - b.minZ() + 1)
                    .append(" em ").append(b.minX()).append("..").append(b.maxX()).append(", ")
                    .append(b.minZ()).append("..").append(b.maxZ());
        }
        var flag = snap.getFlag();
        sb.append("\nBandeira: ").append(flag.getColor().getDisplayName()).append(", emblema ")
                .append(flag.getPattern().getDisplayName()).append(" (")
                .append(flag.getPrimary().getDisplayName()).append('/').append(flag.getSecondary().getDisplayName()).append(')');
        return sb.toString();
    }
}
