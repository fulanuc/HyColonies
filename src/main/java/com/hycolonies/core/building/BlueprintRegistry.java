package com.hycolonies.core.building;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.hycolonies.core.Commodity;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Loads and validates all hand-designed building blueprint JSON files from classpath resources.
 */
public final class BlueprintRegistry {

    public static final String RESOURCE_ROOT = "/Server/HyColonies/Blueprints/";
    private static final Gson GSON = new GsonBuilder().create();

    private static volatile BlueprintRegistry instance;

    private final Map<BuildingType, List<BuildingBlueprint>> byType;

    private BlueprintRegistry(Map<BuildingType, List<BuildingBlueprint>> byType) {
        this.byType = byType;
    }

    public static BlueprintRegistry getInstance() {
        BlueprintRegistry local = instance;
        if (local == null) {
            synchronized (BlueprintRegistry.class) {
                local = instance;
                if (local == null) {
                    local = loadFromClasspath();
                    instance = local;
                }
            }
        }
        return local;
    }

    public static BlueprintRegistry loadFromClasspath() {
        Map<BuildingType, List<BuildingBlueprint>> map = new EnumMap<>(BuildingType.class);
        for (BuildingType t : BuildingType.values()) {
            map.put(t, new ArrayList<>());
        }
        IndexDto index = readJson(RESOURCE_ROOT + "index.json", IndexDto.class);
        if (index == null || index.files == null || index.files.isEmpty()) {
            throw new IllegalStateException("Missing or empty blueprint index at " + RESOURCE_ROOT + "index.json");
        }
        for (String fileName : index.files) {
            BlueprintDto dto = readJson(RESOURCE_ROOT + fileName, BlueprintDto.class);
            if (dto == null) {
                throw new IllegalStateException("Failed to load blueprint resource: " + fileName);
            }
            BuildingBlueprint bp = parseBlueprint(dto, fileName);
            map.get(bp.getBuildingType()).add(bp);
        }
        Map<BuildingType, List<BuildingBlueprint>> frozen = new EnumMap<>(BuildingType.class);
        for (Map.Entry<BuildingType, List<BuildingBlueprint>> e : map.entrySet()) {
            frozen.put(e.getKey(), Collections.unmodifiableList(e.getValue()));
        }
        BlueprintRegistry registry = new BlueprintRegistry(frozen);
        registry.validateAll();
        return registry;
    }

    public List<BuildingBlueprint> getVariants(BuildingType type) {
        return byType.getOrDefault(type, List.of());
    }

    public Optional<BuildingBlueprint> getBlueprint(BuildingType type, String variantId) {
        if (type == null) {
            return Optional.empty();
        }
        List<BuildingBlueprint> variants = getVariants(type);
        if (variants.isEmpty()) {
            return Optional.empty();
        }
        if (variantId == null || variantId.isBlank()) {
            return Optional.of(variants.get(0));
        }
        String norm = variantId.trim().toLowerCase(Locale.ROOT);
        for (BuildingBlueprint bp : variants) {
            if (bp.getVariantId().toLowerCase(Locale.ROOT).equals(norm)) {
                return Optional.of(bp);
            }
        }
        return Optional.empty();
    }

    public BuildingBlueprint getDefault(BuildingType type) {
        List<BuildingBlueprint> variants = getVariants(type);
        if (variants.isEmpty()) {
            throw new IllegalStateException("No blueprints registered for " + type);
        }
        return variants.get(0);
    }

    /**
     * Validates structural invariants:
     * 1. Every BuildingType has at least 2 variants.
     * 2. All variants of a BuildingType share the exact same max-level footprint.
     * 3. Every variant has levels 1..4 and every block in every level fits inside its level-4 footprint.
     */
    public void validateAll() {
        for (BuildingType type : BuildingType.values()) {
            List<BuildingBlueprint> variants = getVariants(type);
            if (variants.size() < 2) {
                throw new IllegalStateException("BuildingType " + type + " must have at least 2 variants");
            }
            int expectedW = variants.get(0).getFootprintWidth();
            int expectedD = variants.get(0).getFootprintDepth();
            for (BuildingBlueprint bp : variants) {
                if (bp.getFootprintWidth() != expectedW || bp.getFootprintDepth() != expectedD) {
                    throw new IllegalStateException("Variant " + bp.getVariantId() + " of " + type
                            + " has footprint " + bp.getFootprintWidth() + "x" + bp.getFootprintDepth()
                            + " != expected " + expectedW + "x" + expectedD);
                }
                FootprintBox box = bp.footprintBounds(0, 0, 0, 0);
                for (int lv = BuildingType.MIN_LEVEL; lv <= BuildingType.MAX_LEVEL; lv++) {
                    BuildingBlueprint.LevelBlueprint lb = bp.getLevel(lv);
                    if (lb == null || lb.localBlocks().isEmpty()) {
                        throw new IllegalStateException("Blueprint " + type + "/" + bp.getVariantId()
                                + " missing blocks for level " + lv);
                    }
                    for (BlueprintBlock block : lb.localBlocks()) {
                        if (!box.contains3D(block.dx(), block.dy(), block.dz())) {
                            throw new IllegalStateException("Block out of reserved footprint in "
                                    + type + "/" + bp.getVariantId() + " lv" + lv + ": " + block + " not in " + box);
                        }
                    }
                }
            }
        }
    }

    private static BuildingBlueprint parseBlueprint(BlueprintDto dto, String source) {
        BuildingType type = BuildingType.parse(dto.buildingType)
                .orElseThrow(() -> new IllegalStateException("Unknown buildingType in " + source + ": " + dto.buildingType));
        Map<Character, PaletteEntry> palette = new LinkedHashMap<>();
        if (dto.palette != null) {
            for (Map.Entry<String, String> e : dto.palette.entrySet()) {
                if (e.getKey() != null && !e.getKey().isEmpty()) {
                    palette.put(e.getKey().charAt(0), parsePaletteEntry(e.getValue(), e.getKey(), source));
                }
            }
        }
        int halfW = dto.footprintWidth / 2;
        int halfD = dto.footprintDepth / 2;

        Map<Integer, BuildingBlueprint.LevelBlueprint> levels = new LinkedHashMap<>();
        if (dto.levels != null) {
            for (LevelDto ldto : dto.levels) {
                Map<Commodity, Integer> mats = new EnumMap<>(Commodity.class);
                if (ldto.materials != null) {
                    for (Map.Entry<String, Integer> m : ldto.materials.entrySet()) {
                        mats.put(Commodity.valueOf(m.getKey()), Math.max(0, m.getValue()));
                    }
                }
                List<BlueprintBlock> blocks = new ArrayList<>();
                if (ldto.layers != null) {
                    for (LayerDto layer : ldto.layers) {
                        if (layer.rows == null) {
                            continue;
                        }
                        for (int rz = 0; rz < layer.rows.size(); rz++) {
                            String row = layer.rows.get(rz);
                            for (int rx = 0; rx < row.length(); rx++) {
                                char ch = row.charAt(rx);
                                PaletteEntry entry = palette.getOrDefault(ch, PaletteEntry.AIR);
                                BlueprintMaterial mat = entry.material();
                                if (mat == BlueprintMaterial.AIR) {
                                    continue;
                                }
                                int dx = rx - halfW;
                                int dz = rz - halfD;
                                blocks.add(new BlueprintBlock(dx, layer.y, dz, mat, mat.defaultBuildStage(layer.y), entry.facing()));
                            }
                        }
                    }
                }
                levels.put(ldto.level, new BuildingBlueprint.LevelBlueprint(ldto.level, mats, blocks));
            }
        }
        return new BuildingBlueprint(
                type,
                dto.variantId,
                dto.displayName,
                dto.footprintWidth,
                dto.footprintDepth,
                dto.maxHeight,
                levels
        );
    }

    /** One palette symbol: a material plus an optional slope facing ({@code "ROOF:N"}). */
    public record PaletteEntry(BlueprintMaterial material, BlockFacing facing) {
        static final PaletteEntry AIR = new PaletteEntry(BlueprintMaterial.AIR, null);
    }

    /**
     * Parses a palette value: {@code "MATERIAL"} or {@code "MATERIAL:FACE"} where FACE is N, E, S or W
     * (the direction the slope descends toward). Unknown materials or faces fail the load.
     */
    public static PaletteEntry parsePaletteEntry(String value, String symbol, String source) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Empty palette entry '" + symbol + "' in " + source);
        }
        String v = value.trim();
        String matName = v;
        BlockFacing facing = null;
        int colon = v.indexOf(':');
        if (colon >= 0) {
            matName = v.substring(0, colon).trim();
            String faceText = v.substring(colon + 1).trim();
            facing = BlockFacing.parse(faceText).orElseThrow(() -> new IllegalStateException(
                    "Invalid facing '" + faceText + "' in palette entry '" + symbol + "': \"" + value
                            + "\" of " + source + " (expected N, E, S or W)"));
        }
        if ("NAMEPLATE".equalsIgnoreCase(matName)) {
            matName = "SIGN";
        }
        BlueprintMaterial mat;
        try {
            mat = BlueprintMaterial.valueOf(matName);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("Unknown material '" + matName + "' in palette entry '" + symbol
                    + "' of " + source, ex);
        }
        return new PaletteEntry(mat, facing);
    }

    private static <T> T readJson(String resourcePath, Class<T> clazz) {
        try (InputStream in = BlueprintRegistry.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                return null;
            }
            try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                return GSON.fromJson(reader, clazz);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Error reading blueprint resource " + resourcePath, e);
        }
    }

    private static final class IndexDto {
        List<String> files;
    }

    private static final class BlueprintDto {
        String buildingType;
        String variantId;
        String displayName;
        int footprintWidth;
        int footprintDepth;
        int maxHeight;
        Map<String, String> palette;
        List<LevelDto> levels;
    }

    private static final class LevelDto {
        int level;
        Map<String, Integer> materials;
        List<LayerDto> layers;
    }

    private static final class LayerDto {
        int y;
        List<String> rows;
    }
}
