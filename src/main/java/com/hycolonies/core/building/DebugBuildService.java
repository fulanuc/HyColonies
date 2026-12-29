package com.hycolonies.core.building;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonyWorldRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Core logic for {@code /hycolonies debugbuild}: instantly completes or upgrades one or all
 * buildings in a colony so admins and artists can inspect real blueprint blocks and sloped roofs.
 */
public final class DebugBuildService {

    public record BuiltEntry(ColonyBuilding building, BuildingBlueprint blueprint, int targetLevel) {
    }

    public record Result(boolean success, String message, ColonySite site, List<BuiltEntry> built) {
    }

    private DebugBuildService() {
    }

    public static Result execute(
            ColonyWorldRegistry registry,
            String colonyQuery,
            String buildingQuery,
            boolean all,
            Integer levelOverride,
            long currentDay
    ) {
        if (registry == null) {
            return new Result(false, "[HyColonies] Registry indisponivel.", null, List.of());
        }
        Optional<ColonySite> optSite = resolveColony(registry, colonyQuery);
        if (optSite.isEmpty()) {
            return new Result(false, "[HyColonies] Colonia nao encontrada: " + colonyQuery, null, List.of());
        }
        ColonySite site = optSite.get();
        site.ensureBuildingsInitialized();

        if (!all && (buildingQuery == null || buildingQuery.isBlank())) {
            return new Result(false,
                    "[HyColonies] Informe --building=<id|tipo> ou --all. Ex: /hycolonies debugbuild --colony="
                            + site.getId() + " --all --level=1",
                    site, List.of());
        }

        if (levelOverride != null && (levelOverride < 1 || levelOverride > BuildingType.MAX_LEVEL)) {
            return new Result(false,
                    "[HyColonies] Nivel invalido: " + levelOverride + " (use 1.." + BuildingType.MAX_LEVEL + ").",
                    site, List.of());
        }

        BlueprintRegistry bpReg = BlueprintRegistry.getInstance();
        List<ColonyBuilding> targets = new ArrayList<>();
        if (all) {
            if (site.getBuildings().isEmpty()) {
                BuildingBlueprint thBp = bpReg.getDefault(BuildingType.TOWN_HALL);
                BuildingManager.ActionResult seeded = BuildingManager.placeBuilding(
                        site, BuildingType.TOWN_HALL, thBp.getVariantId(),
                        site.getX(), site.getY(), site.getZ(), 0, false, currentDay);
                if (!seeded.success()) {
                    return new Result(false, "[HyColonies] Falha ao criar Prefeitura inicial: " + seeded.message(),
                            site, List.of());
                }
            }
            for (ColonyBuilding b : site.getBuildings()) {
                if (b != null) {
                    targets.add(b);
                }
            }
        } else {
            Optional<ColonyBuilding> found = findBuilding(site, buildingQuery);
            if (found.isEmpty()) {
                return new Result(false, "[HyColonies] Predio nao encontrado em " + site.getName() + ": " + buildingQuery,
                        site, List.of());
            }
            targets.add(found.get());
        }

        List<BuiltEntry> entries = new ArrayList<>();
        for (ColonyBuilding b : targets) {
            int targetLevel = levelOverride != null
                    ? levelOverride
                    : (b.getLevel() <= 0
                            ? Math.max(1, Math.min(BuildingType.MAX_LEVEL, b.getTargetLevel()))
                            : Math.min(BuildingType.MAX_LEVEL, b.getLevel() + 1));
            BuildingBlueprint bp = bpReg.getBlueprint(b.getType(), b.getVariantId())
                    .orElse(bpReg.getDefault(b.getType()));
            if (bp == null) {
                continue;
            }
            // Complete any active build order for this building cleanly
            site.getBuildOrderQueue().getActiveOrderForBuilding(b.getId()).ifPresent(order -> {
                order.setStage(BuildStage.COMPLETE);
                order.setStageProgress(1.0);
                order.setCompleted(true);
                order.setBlockedReason(null);
            });
            b.syncSavedBoundsFromBlueprint();
            b.setLevel(targetLevel);
            b.setTargetLevel(targetLevel);
            b.setState(ColonyBuilding.State.ACTIVE);
            b.setBlockedReason(null);
            entries.add(new BuiltEntry(b, bp, targetLevel));
        }

        if (entries.isEmpty()) {
            return new Result(false, "[HyColonies] Nenhum predio com blueprint valido para construir.", site, List.of());
        }
        StringBuilder summary = new StringBuilder();
        summary.append("[HyColonies] debugbuild em ").append(site.getName()).append(": ");
        for (int i = 0; i < entries.size(); i++) {
            BuiltEntry e = entries.get(i);
            if (i > 0) summary.append(", ");
            summary.append(e.building().getId())
                    .append(" (").append(e.building().getType().getDisplayName())
                    .append(" Nv ").append(e.targetLevel()).append(")");
        }
        return new Result(true, summary.toString(), site, entries);
    }

    private static Optional<ColonySite> resolveColony(ColonyWorldRegistry registry, String query) {
        if (query != null && !query.isBlank()) {
            Optional<ColonySite> exact = registry.findSite(query.trim());
            if (exact.isPresent()) {
                return exact;
            }
            String low = query.trim().toLowerCase(Locale.ROOT);
            for (ColonySite s : registry.getSites()) {
                if (s != null && s.getName() != null && s.getName().toLowerCase(Locale.ROOT).equals(low)) {
                    return Optional.of(s);
                }
            }
            return Optional.empty();
        }
        return registry.getSites().stream().findFirst();
    }

    private static Optional<ColonyBuilding> findBuilding(ColonySite site, String query) {
        String q = query.trim();
        Optional<ColonyBuilding> byId = site.findBuilding(q);
        if (byId.isPresent()) {
            return byId;
        }
        String low = q.toLowerCase(Locale.ROOT);
        for (ColonyBuilding b : site.getBuildings()) {
            if (b == null) continue;
            if (b.getId() != null && b.getId().toLowerCase(Locale.ROOT).equals(low)) {
                return Optional.of(b);
            }
            if (b.getType() != null && (b.getType().name().toLowerCase(Locale.ROOT).equals(low)
                    || b.getType().getDisplayName().toLowerCase(Locale.ROOT).equals(low))) {
                return Optional.of(b);
            }
        }
        return Optional.empty();
    }
}
