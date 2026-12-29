package com.hycolonies.core;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.hycolonies.core.building.BuildingManager;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Clean JSON persistence codec for {@link ColonyWorldRegistry}.
 *
 * <p>Both directions go through a {@link JsonElement} tree. Gson serializes a {@code Map} by writing
 * every entry of {@code entrySet()} as-is, so a map that iterates the same key twice (for example a
 * Gson {@code LinkedTreeMap} of ranks that was mutated into holding two nodes with the same key)
 * produces a JSON object with duplicate names such as {@code "OWNER"}. Building a tree first stores
 * maps in {@code JsonObject}, whose members are unique, so the written file never contains duplicate
 * keys (last occurrence wins). On load, parsing into a tree first likewise collapses duplicate names
 * (last occurrence wins) instead of failing with {@code JsonSyntaxException: duplicate key}, so saves
 * written by older builds that contain duplicates still load.</p>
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
        canonicalizePermissions(registry);
        JsonElement tree = GSON.toJsonTree(registry);
        return GSON.toJson(tree);
    }

    /**
     * Rebuilds the rank and player maps of every colony as plain {@link java.util.LinkedHashMap}s keyed
     * by the normalized rank id (upper case, trimmed) / uuid, so keys that only differ by case or
     * spacing cannot be written as two entries and later collide. Later entries win.
     */
    static void canonicalizePermissions(ColonyWorldRegistry registry) {
        if (registry == null) {
            return;
        }
        for (ColonySite site : registry.getSites()) {
            if (site == null) {
                continue;
            }
            com.hycolonies.core.permission.ColonyPermissions p = site.getPermissions();
            java.util.Map<String, com.hycolonies.core.permission.ColonyRank> ranks = p.getRanks();
            java.util.LinkedHashMap<String, com.hycolonies.core.permission.ColonyRank> fixedRanks = new java.util.LinkedHashMap<>();
            for (java.util.Map.Entry<String, com.hycolonies.core.permission.ColonyRank> e : new java.util.ArrayList<>(ranks.entrySet())) {
                String key = e.getKey() == null ? null : com.hycolonies.core.permission.ColonyRank.normalizeId(e.getKey());
                if (key == null || key.isBlank()) {
                    continue;
                }
                com.hycolonies.core.permission.ColonyRank rank = e.getValue();
                if (rank != null) {
                    rank.ensureInitialized();
                }
                fixedRanks.put(key, rank);
            }
            ranks.clear();
            ranks.putAll(fixedRanks);

            java.util.Map<String, com.hycolonies.core.permission.ColonyPermissions.PlayerEntry> players = p.getPlayers();
            java.util.LinkedHashMap<String, com.hycolonies.core.permission.ColonyPermissions.PlayerEntry> fixedPlayers = new java.util.LinkedHashMap<>();
            for (java.util.Map.Entry<String, com.hycolonies.core.permission.ColonyPermissions.PlayerEntry> e : new java.util.ArrayList<>(players.entrySet())) {
                if (e.getKey() == null) {
                    continue;
                }
                fixedPlayers.put(e.getKey().trim().toLowerCase(java.util.Locale.ROOT), e.getValue());
            }
            players.clear();
            players.putAll(fixedPlayers);
        }
    }

    public static ColonyWorldRegistry fromJson(String json) {
        if (json == null || json.isBlank()) {
            return new ColonyWorldRegistry();
        }
        JsonElement tree = JsonParser.parseString(json);
        if (tree == null || tree.isJsonNull()) {
            return new ColonyWorldRegistry();
        }
        ColonyWorldRegistry loaded = GSON.fromJson(tree, ColonyWorldRegistry.class);
        if (loaded == null) {
            return new ColonyWorldRegistry();
        }
        loaded.ensureInitialized();
        canonicalizePermissions(loaded);
        for (ColonySite site : loaded.getSites()) {
            com.hycolonies.core.housing.HousingRegistry.reconcile(site);
            com.hycolonies.core.housing.HousingRegistry.autoAssignSilently(site);
        }

        if (!json.contains("\"buildings\"")) {
            for (ColonySite site : loaded.getSites()) {
                BuildingManager.migrateLegacySite(site);
            }
        }
        return loaded;
    }

    public static void saveToFile(ColonyWorldRegistry registry, Path targetFile) throws IOException {
        registry.setLastSavedEpochMillis(System.currentTimeMillis());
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
