package com.hycolonies.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Clean JSON persistence codec for {@link ColonyWorldRegistry}.
 */
public final class ColonyPersistenceCodec {

    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .serializeNulls()
            .create();

    private ColonyPersistenceCodec() {
    }

    public static String toJson(ColonyWorldRegistry registry) {
        registry.ensureInitialized();
        return GSON.toJson(registry);
    }

    public static ColonyWorldRegistry fromJson(String json) {
        if (json == null || json.isBlank()) {
            return new ColonyWorldRegistry();
        }
        ColonyWorldRegistry loaded = GSON.fromJson(json, ColonyWorldRegistry.class);
        if (loaded == null) {
            return new ColonyWorldRegistry();
        }
        loaded.ensureInitialized();
        return loaded;
    }

    public static void saveToFile(ColonyWorldRegistry registry, Path targetFile) throws IOException {
        Path parent = targetFile.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path tempFile = targetFile.resolveSibling(targetFile.getFileName() + ".tmp");
        Files.writeString(tempFile, toJson(registry), StandardCharsets.UTF_8);
        Files.move(tempFile, targetFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    public static ColonyWorldRegistry loadFromFile(Path sourceFile, long defaultWorldSeed) throws IOException {
        if (!Files.exists(sourceFile)) {
            return new ColonyWorldRegistry(defaultWorldSeed);
        }
        String json = Files.readString(sourceFile, StandardCharsets.UTF_8);
        return fromJson(json);
    }
}
