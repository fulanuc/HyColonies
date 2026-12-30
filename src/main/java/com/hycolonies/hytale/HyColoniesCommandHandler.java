package com.hycolonies.hytale;

import com.hycolonies.core.CaravanRecord;
import com.hycolonies.core.ColonyEconomyState;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyStage;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.Commodity;
import com.hycolonies.core.RelationTier;
import com.hycolonies.core.WorldTimeCoordinator;
import com.hycolonies.core.building.BuildOrder;
import com.hycolonies.core.building.BuildingManager;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.RemovalLogEntry;
import com.hycolonies.core.building.StoredItemEntry;
import com.hycolonies.core.building.WarehouseStorageService;
import com.hycolonies.core.colonist.ColonistProgression;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.request.ClipboardSnapshot;
import com.hycolonies.core.request.ColonistBubbleService;
import com.hycolonies.core.request.ColonyRequest;
import com.hycolonies.core.request.CourierEngine;
import com.hycolonies.core.request.CourierTaskState;
import com.hycolonies.core.request.RequestManager;
import com.hycolonies.core.request.WarehouseChestAccessor;
import com.hycolonies.core.request.WarehouseMinimumStockService;
import com.hycolonies.core.colonist.ColonistSkill;
import com.hycolonies.core.colonist.SkillProgress;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure, server-agnostic command logic backing the Hytale /hycolonies command suite.
 */
public class HyColoniesCommandHandler {

    private final WorldTimeCoordinator coordinator;
    private final Runnable onMutationSave;

    public HyColoniesCommandHandler(WorldTimeCoordinator coordinator) {
        this(coordinator, () -> {});
    }

    public HyColoniesCommandHandler(WorldTimeCoordinator coordinator, Runnable onMutationSave) {
        this.coordinator = Objects.requireNonNull(coordinator, "coordinator");
        this.onMutationSave = onMutationSave != null ? onMutationSave : () -> {};
    }

    public String handleStatus() {
        ColonyWorldRegistry reg = coordinator.getRegistry();
        long inTransit = reg.getCaravans().stream()
                .filter(c -> c.getStatus() == CaravanRecord.Status.IN_TRANSIT).count();
        long delivered = reg.getCaravans().stream()
                .filter(c -> c.getStatus() == CaravanRecord.Status.DELIVERED).count();
        return String.format(
                Locale.US,
                "[HyColonies] Day %d | Sites: %d (Thriving: %d, Reviving: %d, Failed: %d, Dormant: %d) | Caravans: %d active / %d delivered | Threats logged: %d",
                reg.getCurrentDay(),
                reg.getSites().size(),
                reg.countByStage(ColonyStage.THRIVING_COLONY),
                reg.countReviving(),
                reg.countByStage(ColonyStage.FAILED_RUIN),
                reg.countByStage(ColonyStage.DORMANT_RUIN),
                inTransit,
                delivered,
                reg.getRecentThreats().size()
        );
    }

    public String handleList() {
        ColonyWorldRegistry reg = coordinator.getRegistry();
        if (reg.getSites().isEmpty()) {
            return "[HyColonies] No registered colonies or ruins yet. Use /hycolonies found <name> [specialization].";
        }
        StringBuilder sb = new StringBuilder("[HyColonies] Registered Sites (Day ")
                .append(reg.getCurrentDay()).append("):");
        for (ColonySite site : reg.getSites()) {
            ColonyEconomyState eco = site.getEconomy();
            sb.append('\n').append(String.format(
                    Locale.US,
                    " - %s (%s) | %s | %s | %s | Pop: %dN/%dC | Treasury: %.1f HyCoins | Prosperity: %.1f",
                    site.getId(),
                    site.getName(),
                    site.getOriginType(),
                    site.getStage(),
                    site.getSpecialization(),
                    eco.getNativeResidents(),
                    eco.getColonists(),
                    eco.getTreasuryHyCoins(),
                    eco.getProsperityIndex()
            ));
        }
        return sb.toString();
    }

    public String handleInspect(String id) {
        if (id == null || id.isBlank()) {
            return "[HyColonies] Usage: /hycolonies inspect <id>";
        }
        Optional<ColonySite> opt = coordinator.getRegistry().findSite(id);
        if (opt.isEmpty()) {
            return "[HyColonies] Colony not found: " + id;
        }
        ColonySite site = opt.get();
        ColonyEconomyState eco = site.getEconomy();
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(
                Locale.US,
                "[HyColonies] %s (%s) @ (%d, %d, %d)",
                site.getName(), site.getId(), site.getX(), site.getY(), site.getZ()
        )).append('\n');
        sb.append(String.format(
                Locale.US,
                " Origin: %s | Stage: %s (progress %dd, cooldown %dd) | Spec: %s",
                site.getOriginType(), site.getStage(), site.getStageProgressDays(),
                site.getFailureCooldownDays(), site.getSpecialization()
        )).append('\n');
        sb.append(String.format(
                Locale.US,
                " Population: %d Native / %d Colonists (Total %d/%d) | Treasury: %.2f HyCoins | Prosperity: %.1f | Defense: %.1f",
                eco.getNativeResidents(), eco.getColonists(), eco.getTotalPopulation(), com.hycolonies.core.housing.PopulationCap.of(site),
                eco.getTreasuryHyCoins(), eco.getProsperityIndex(), eco.getDefenseRating()
        )).append('\n');
        sb.append(" Stocks & Prices:");
        for (Commodity c : Commodity.values()) {
            sb.append(String.format(Locale.US, " %s=%.1f(@%.2f)", c.name(), eco.getStock(c), eco.getPrice(c)));
        }
        sb.append('\n').append(String.format(
                Locale.US,
                " Trade & Defense: Sent=%d Recv=%d | Raids Survived=%d Lost=%d",
                site.getTotalCaravansSent(), site.getTotalCaravansReceived(),
                site.getTotalRaidsSurvived(), site.getTotalRaidsLost()
        ));
        return sb.toString();
    }

    /** Admin-only debug report of the hidden NPC growth governor. */
    public String handleDebugGrowth() {
        return coordinator.getGrowthGovernor().debugReport(coordinator.getRegistry());
    }

    public String handleTick(int days) {
        int clamped = Math.max(1, Math.min(365, days));
        coordinator.advanceDays(clamped);
        onMutationSave.run();
        return String.format(
                Locale.US,
                "[HyColonies] Simulated %d day(s). %s",
                clamped,
                handleStatus()
        );
    }

    public String handleCaravans() {
        List<CaravanRecord> caravans = coordinator.getRegistry().getCaravans();
        if (caravans.isEmpty()) {
            return "[HyColonies] No caravans have been dispatched yet.";
        }
        StringBuilder sb = new StringBuilder("[HyColonies] Caravans (showing latest up to 15):");
        int start = Math.max(0, caravans.size() - 15);
        for (int i = start; i < caravans.size(); i++) {
            CaravanRecord c = caravans.get(i);
            sb.append('\n').append(String.format(
                    Locale.US,
                    " - %s: %s -> %s | %.1f %s @ %.2f | Day %d->%d | %s (Profit: %.1f)",
                    c.getId(), c.getOriginColonyId(), c.getDestinationColonyId(),
                    c.getQuantity(), c.getCommodity(), c.getUnitPrice(),
                    c.getDepartedDay(), c.getArrivalDay(), c.getStatus(), c.getProfitHyCoins()
            ));
        }
        return sb.toString();
    }

    public String handleDiplomacy() {
        Map<String, Integer> pairs = coordinator.getRegistry().getDiplomacy().getAllPairs();
        if (pairs.isEmpty()) {
            return "[HyColonies] No diplomatic relations recorded yet (all active colonies start NEUTRAL).";
        }
        StringBuilder sb = new StringBuilder("[HyColonies] Diplomatic Matrix:");
        for (Map.Entry<String, Integer> entry : pairs.entrySet()) {
            int rep = entry.getValue();
            sb.append('\n').append(String.format(
                    Locale.US,
                    " - %s : %+d (%s)",
                    entry.getKey().replace("::", " <-> "),
                    rep,
                    RelationTier.fromReputation(rep)
            ));
        }
        return sb.toString();
    }

    public String handleFound(String name, String rawSpecialization, int x, int y, int z) {
        if (name == null || name.isBlank()) {
            return "[HyColonies] Usage: /hycolonies found <name> [specialization]";
        }
        ColonySpecialization spec = ColonySpecialization.parseOrDefault(rawSpecialization, ColonySpecialization.MIXED);
        ColonyWorldRegistry reg = coordinator.getRegistry();
        String id = reg.generateSlugId(name);
        ColonySite created = reg.registerPlayerColony(id, name.trim(), x, y, z, spec);
        onMutationSave.run();
        return String.format(
                Locale.US,
                "[HyColonies] Founded player colony '%s' (id=%s, spec=%s) at (%d, %d, %d).",
                created.getName(), created.getId(), created.getSpecialization(), x, y, z
        );
    }

    public String handleCitizens(String colonyId) {
        ColonyWorldRegistry reg = coordinator.getRegistry();
        if (colonyId == null || colonyId.isBlank()) {
            if (reg.getSites().isEmpty()) {
                return "[HyColonies] No registered colonies yet.";
            }
            StringBuilder sb = new StringBuilder("[HyColonies] Colonists by Colony (Day ")
                    .append(reg.getCurrentDay()).append("):");
            for (ColonySite site : reg.getSites()) {
                List<ColonistRecord> roster = site.getColonists();
                double avgLvl = roster.isEmpty() ? 0.0
                        : roster.stream().mapToInt(ColonistRecord::getOverallLevel).average().orElse(0.0);
                sb.append('\n').append(String.format(
                        Locale.US,
                        " - %s (%s): %d/%d colonists | Avg Role Lv: %.1f | Use /hycolonies citizens %s",
                        site.getId(), site.getName(), roster.size(), com.hycolonies.core.housing.PopulationCap.of(site), avgLvl, site.getId()
                ));
            }
            return sb.toString();
        }

        Optional<ColonySite> opt = reg.findSite(colonyId);
        if (opt.isEmpty()) {
            return "[HyColonies] Colony not found: " + colonyId;
        }
        ColonySite site = opt.get();
        List<ColonistRecord> roster = site.getColonists();
        if (roster.isEmpty()) {
            return "[HyColonies] Colony '" + site.getName() + "' has no individual colonists yet.";
        }
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(
                Locale.US,
                "[HyColonies] Colonists of %s (%s) — %d/%d total (Day %d):",
                site.getName(), site.getId(), roster.size(), com.hycolonies.core.housing.PopulationCap.of(site), reg.getCurrentDay()
        ));
        for (ColonistRecord c : roster) {
            sb.append('\n').append(String.format(
                    Locale.US,
                    " - %s | %s | %s | Nv %d (Avg %.1f, Cap %d) | Fel %.1f | Sac %.0f/20",
                    c.getId(),
                    c.getName(),
                    ColonistRecord.roleDisplayName(c.getRole()),
                    c.getOverallLevel(),
                    c.getAverageSkillLevel(),
                    c.getSkillCap(),
                    c.getHappiness(),
                    c.getSaturation()
            ));
        }
        return sb.toString();
    }

    public String handleCitizenInspect(String colonistIdOrName) {
        if (colonistIdOrName == null || colonistIdOrName.isBlank()) {
            return "[HyColonies] Usage: /hycolonies citizen <colonistId>";
        }
        ColonyWorldRegistry reg = coordinator.getRegistry();
        Optional<ColonistRecord> cOpt = reg.findColonistById(colonistIdOrName);
        if (cOpt.isEmpty()) {
            return "[HyColonies] Colonist not found: " + colonistIdOrName;
        }
        ColonistRecord c = cOpt.get();
        String colonyName = reg.findSiteForColonist(c.getId()).map(ColonySite::getName).orElse("?");
        ColonistProgression.RoleSkillPair pair = ColonistProgression.jobSkills(c.getRole());
        int cap = c.getSkillCap();

        StringBuilder sb = new StringBuilder();
        sb.append(String.format(
                Locale.US,
                "[HyColonies] %s (%s) | %s @ %s | Nv %d (Avg %.2f) | Cap %d (Casa Nv %d, Trabalho Nv %d) | Fel %.1f | Sac %.1f/20",
                c.getName(),
                c.getId(),
                ColonistRecord.roleDisplayName(c.getRole()),
                colonyName,
                c.getOverallLevel(),
                c.getAverageSkillLevel(),
                cap,
                c.getHousingLevel(),
                c.getWorkBuildingLevel(),
                c.getHappiness(),
                c.getSaturation()
        ));
        for (ColonistSkill skill : ColonistSkill.values()) {
            SkillProgress prog = c.getSkill(skill);
            double needed = ColonistProgression.xpNeededForNext(prog.getLevel());
            String tag = skill == pair.primary() ? " [PRIM]"
                    : skill == pair.secondary() ? " [SEC]"
                    : "";
            sb.append('\n').append(String.format(
                    Locale.US,
                    " - %s%s: Nv %d/%d (%.1f/%.1f XP)",
                    skill.displayName(), tag, prog.getLevel(), cap, prog.getXp(), needed
            ));
        }
        return sb.toString();
    }

    public String execute(String... args) {
        if (args == null || args.length == 0) {
            return handleStatus();
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        return switch (sub) {
            case "status" -> handleStatus();
            case "list" -> handleList();
            case "inspect" -> handleInspect(args.length > 1 ? args[1] : null);
            case "tick" -> {
                int days = 1;
                if (args.length > 1) {
                    try {
                        days = Integer.parseInt(args[1]);
                    } catch (NumberFormatException ignored) {
                        yield "[HyColonies] Invalid day count: " + args[1];
                    }
                }
                yield handleTick(days);
            }
            case "caravans" -> handleCaravans();
            case "diplomacy" -> handleDiplomacy();
            case "citizens", "colonists" -> handleCitizens(args.length > 1 ? args[1] : null);
            case "citizen" -> handleCitizenInspect(args.length > 1 ? args[1] : null);
            case "found" -> handleFound(
                    args.length > 1 ? args[1] : null,
                    args.length > 2 ? args[2] : null,
                    0, 64, 0
            );
            default -> "[HyColonies] Unknown subcommand '" + sub
                    + "'. Available: status, list, inspect <id>, tick [days], caravans, diplomacy, citizens [colony], citizen <id>, found <name> [specialization]";
        };
    }

    public String handleBuildings(String colonyQuery) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colônia não encontrada.";
        }
        ColonySite site = opt.get();
        StringBuilder sb = new StringBuilder("[HyColonies] Prédios de ")
                .append(site.getName())
                .append(" (Prefeitura Nv ").append(site.getTownHallLevel()).append("/4):");
        if (site.getBuildings().isEmpty()) {
            sb.append("\n - Nenhum prédio registrado ainda. Use /hycolonies placebuilding <colônia> <tipo> [planta].");
            return sb.toString();
        }
        for (ColonyBuilding b : site.getBuildings()) {
            sb.append(String.format(
                    Locale.US,
                    "\n - %s | %s (%s) Nv %d/4 | %s | Area %dx%d em (%d,%d,%d)",
                    b.getId(), b.getType().getDisplayName(), b.getVariantId(),
                    b.getLevel(), b.getState().name(),
                    b.getFootprintWidth(), b.getFootprintDepth(),
                    b.getAnchorX(), b.getAnchorY(), b.getAnchorZ()
            ));
        }
        List<BuildOrder> active = site.getBuildOrderQueue().getActiveOrders();
        if (!active.isEmpty()) {
            sb.append("\nOrdens de obra ativas:");
            for (BuildOrder o : active) {
                sb.append(String.format(
                        Locale.US, "\n * %s %s Nv %d->%d [%s %.0f%%]",
                        o.getOrderType(), o.getBuildingId(), o.getFromLevel(), o.getToLevel(),
                        o.getStage().getLabel(), o.getOverallProgress() * 100.0
                ) + String.format(Locale.US, " blocos %d/%d", o.getBlocksPlaced(), o.getTotalBlocks())
                        + (o.getBlockedReason() != null && !o.getBlockedReason().isBlank()
                        ? " - " + o.getBlockedReason() : ""));
            }
        }
        return sb.toString();
    }

    public String handlePlaceBuilding(
            String colonyQuery,
            String typeRaw,
            String variantId,
            int x,
            int y,
            int z,
            int rotationSteps,
            boolean mirrored
    ) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colônia não encontrada: " + colonyQuery;
        }
        Optional<BuildingType> optType = BuildingType.parse(typeRaw);
        if (optType.isEmpty()) {
            return "[HyColonies] Tipo de prédio inválido: " + typeRaw
                    + ". Opções: TOWN_HALL, HOUSE, BUILDER_HUT, FARM, LUMBER_CAMP, WAREHOUSE, COURIER_HUT, TAVERN.";
        }
        BuildingManager.ActionResult res = BuildingManager.placeBuilding(
                opt.get(), optType.get(), variantId, x, y, z, rotationSteps, mirrored,
                coordinator.getRegistry().getCurrentDay()
        );
        if (res.success()) {
            onMutationSave.run();
        }
        return "[HyColonies] " + res.message();
    }

    public String handleUpgradeBuilding(
            String colonyQuery,
            String buildingId,
            int heldCaneTier,
            BuildingManager.BlockReader reader
    ) {
        return handleUpgradeBuilding(colonyQuery, buildingId, heldCaneTier, reader, BuildingManager.EMPTY_CONTAINER_READER);
    }

    public String handleUpgradeBuilding(
            String colonyQuery,
            String buildingId,
            int heldCaneTier,
            BuildingManager.BlockReader reader,
            BuildingManager.ContainerReader containerReader
    ) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colônia não encontrada: " + colonyQuery;
        }
        BuildingManager.ActionResult res = BuildingManager.requestUpgrade(
                coordinator.getRegistry(),
                coordinator.getGrowthGovernor(),
                opt.get(),
                buildingId,
                heldCaneTier,
                reader,
                containerReader,
                coordinator.getRegistry().getCurrentDay()
        );
        if (res.success()) {
            onMutationSave.run();
        }
        return "[HyColonies] " + res.message();
    }

    public String handleWarehouse(String colonyQuery) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colônia não encontrada: " + colonyQuery;
        }
        ColonySite site = opt.get();
        int chests = WarehouseStorageService.countWarehouseChests(site);
        int cap = WarehouseStorageService.totalSlotCapacity(site);
        int used = WarehouseStorageService.usedSlotCount(site);
        int pendingQty = WarehouseStorageService.totalPendingQuantity(site);
        StringBuilder sb = new StringBuilder("[HyColonies] Armazém de ").append(site.getName())
                .append(": ").append(chests).append(" bau(s), ")
                .append(used).append("/").append(cap).append(" slots usados, ")
                .append(pendingQty).append(" item(ns) no estoque pendente.");
        if (!site.getPendingWarehouseStorage().isEmpty()) {
            sb.append("\n Pendentes:");
            for (StoredItemEntry e : site.getPendingWarehouseStorage()) {
                sb.append("\n  - ").append(e);
            }
        }
        List<RemovalLogEntry> log = site.getRemovalLog();
        if (!log.isEmpty()) {
            sb.append("\n Ultimas remocoes da obra (").append(log.size()).append("):");
            int start = Math.max(0, log.size() - 10);
            for (int i = start; i < log.size(); i++) {
                sb.append("\n  - ").append(log.get(i).formatSummary());
            }
        }
        return sb.toString();
    }

    public String handleHire(String colonyQuery, String buildingId, String colonistId) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colônia não encontrada: " + colonyQuery;
        }
        BuildingManager.ActionResult res = BuildingManager.hireWorker(opt.get(), buildingId, colonistId);
        if (res.success()) {
            onMutationSave.run();
        }
        return "[HyColonies] " + res.message();
    }

    public String handleFire(String colonyQuery, String colonistId) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colônia não encontrada: " + colonyQuery;
        }
        BuildingManager.ActionResult res = BuildingManager.fireWorker(opt.get(), colonistId);
        if (res.success()) {
            onMutationSave.run();
        }
        return "[HyColonies] " + res.message();
    }

    public String handleHouse(String colonyQuery, String buildingId, String colonistId) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colônia não encontrada: " + colonyQuery;
        }
        BuildingManager.ActionResult res = BuildingManager.assignResident(opt.get(), buildingId, colonistId);
        if (res.success()) {
            onMutationSave.run();
        }
        return "[HyColonies] " + res.message();
    }


    public String handleUnhouse(String colonyQuery, String colonistQuery) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colônia não encontrada: " + colonyQuery;
        }
        ColonySite site = opt.get();
        ColonistRecord found = null;
        for (ColonistRecord c : site.getColonists()) {
            if (c != null && (c.getId().equalsIgnoreCase(colonistQuery) || c.getName().equalsIgnoreCase(colonistQuery))) {
                found = c;
                break;
            }
        }
        if (found == null) {
            return "[HyColonies] Colono não encontrado: " + colonistQuery;
        }
        String msg = com.hycolonies.core.housing.HousingRegistry.unassign(site, found.getId(), "jogador");
        onMutationSave.run();
        return "[HyColonies] " + msg;
    }

    public String handleRequests(String colonyQuery) {
        return handleClipboard(colonyQuery);
    }

    public String handleClipboard(String colonyQuery) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colônia não encontrada: " + colonyQuery;
        }
        ColonySite site = opt.get();
        RequestManager.resolveAll(site, coordinator.getRegistry().getCurrentDay(), WarehouseChestAccessor.SIMULATION);
        ClipboardSnapshot snap = ClipboardSnapshot.build(site, WarehouseChestAccessor.SIMULATION);
        return snap.formatText();
    }

    public String handleFulfill(String colonyQuery, String requestId, int quantity) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colônia não encontrada: " + colonyQuery;
        }
        ColonySite site = opt.get();
        boolean ok = RequestManager.fulfillByPlayer(
                site, requestId, quantity, coordinator.getRegistry().getCurrentDay());
        if (!ok) {
            return "[HyColonies] Pedido não encontrado ou já encerrado: " + requestId;
        }
        ColonistBubbleService.refreshBubbles(site);
        onMutationSave.run();
        return "[HyColonies] Pedido " + requestId + " atendido em " + site.getName() + ".";
    }

    public String handleCouriers(String colonyQuery) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colônia não encontrada: " + colonyQuery;
        }
        ColonySite site = opt.get();
        int cap = CourierEngine.totalCourierCapacity(site);
        List<ColonistRecord> couriers = CourierEngine.findActiveCouriers(site);
        List<ColonyRequest> queue = RequestManager.getWarehouseDeliveryQueue(site);
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.US,
                "=== Entregadores de %s (%s) ===%nCapacidade de Entregadores: %d | Ativos: %d | Fila do Armazém: %d%n",
                site.getName(), site.getId(), cap, couriers.size(), queue.size()));
        if (couriers.isEmpty()) {
            sb.append("Nenhum Entregador ativo (construa uma Cabana do Entregador / COURIER_HUT).\n");
        } else {
            for (ColonistRecord c : couriers) {
                CourierTaskState task = site.findCourierTask(c.getId()).orElse(null);
                String phase = task != null ? task.getPhase().name() : "IDLE";
                String carrying = (task != null && task.getCarryingQuantity() > 0)
                        ? (task.getCarryingQuantity() + "x " + task.getCarryingItemId())
                        : "vazio";
                sb.append(String.format(Locale.US,
                        " - %s (%s) | Nv %d | Estado: %s | Carregando: %s | Inventario: %d/%d slots%n",
                        c.getName(), c.getId(), c.getOverallLevel(), phase, carrying,
                        c.getInventory().usedSlots(), c.getInventory().getSlotCapacity()));
            }
        }
        return sb.toString().trim();
    }

    public String handleMinStock(String colonyQuery, String buildingId, String itemId, Integer qty) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colônia não encontrada: " + colonyQuery;
        }
        ColonySite site = opt.get();
        if (buildingId != null && !buildingId.isBlank() && itemId != null && !itemId.isBlank() && qty != null) {
            boolean ok = WarehouseMinimumStockService.setRule(site, buildingId, itemId, qty);
            if (!ok) {
                return "[HyColonies] Prédio não encontrado: " + buildingId;
            }
            WarehouseMinimumStockService.evaluateColony(
                    site, coordinator.getRegistry().getCurrentDay(), WarehouseChestAccessor.SIMULATION);
            onMutationSave.run();
            return "[HyColonies] Estoque mínimo atualizado: " + buildingId + " -> " + itemId + " = " + qty;
        }
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.US, "=== Estoque Mínimo de %s (%s) ===%n", site.getName(), site.getId()));
        int rulesCount = 0;
        for (ColonyBuilding b : site.getBuildings()) {
            if (!b.getMinimumStockRules().isEmpty()) {
                sb.append(" - ").append(b.getId()).append(" (").append(b.getType().getDisplayName()).append("):\n");
                for (Map.Entry<String, Integer> e : b.getMinimumStockRules().entrySet()) {
                    int cur = b.getBuildingStockQuantity(e.getKey());
                    sb.append(String.format(Locale.US, "    * %s: %d/%d%n", e.getKey(), cur, e.getValue()));
                    rulesCount++;
                }
            }
        }
        if (rulesCount == 0) {
            sb.append("Nenhuma regra de estoque mínimo configurada.\n");
        }
        return sb.toString().trim();
    }

    public String handleRepair(String colonyQuery, String buildingId) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colônia não encontrada: " + colonyQuery;
        }
        BuildingManager.ActionResult res = BuildingManager.queueRepairOrder(
                opt.get(), buildingId, coordinator.getRegistry().getCurrentDay());
        if (res.success()) {
            onMutationSave.run();
        }
        return "[HyColonies] " + res.message();
    }

    public String handleDeconstruct(String colonyQuery, String buildingId) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colônia não encontrada: " + colonyQuery;
        }
        BuildingManager.ActionResult res = BuildingManager.queueDeconstructOrder(
                opt.get(), buildingId, coordinator.getRegistry().getCurrentDay());
        if (res.success()) {
            onMutationSave.run();
        }
        return "[HyColonies] " + res.message();
    }

    private Optional<ColonySite> resolveColony(String query) {
        ColonyWorldRegistry reg = coordinator.getRegistry();
        if (query == null || query.isBlank()) {
            return reg.getSites().stream().findFirst();
        }
        return reg.findSite(query).or(() -> reg.getSites().stream()
                .filter(s -> s.getName().equalsIgnoreCase(query))
                .findFirst());
    }
}
