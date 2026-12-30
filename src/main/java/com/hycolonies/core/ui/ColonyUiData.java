package com.hycolonies.core.ui;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.building.BuildOrder;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.StoredItemEntry;
import com.hycolonies.core.building.WarehouseStorageService;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.eventlog.ColonyEventCategory;
import com.hycolonies.core.eventlog.ColonyEventEntry;
import com.hycolonies.core.eventlog.ColonyEventLog;
import com.hycolonies.core.flag.ColonyColor;
import com.hycolonies.core.flag.ColonyFlag;
import com.hycolonies.core.flag.EmblemPattern;
import com.hycolonies.core.flag.FlagAssets;
import com.hycolonies.core.request.ColonyRequest;
import com.hycolonies.core.request.CourierEngine;
import com.hycolonies.core.request.CourierTaskState;
import com.hycolonies.core.request.RequestManager;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Pure view-model data for the Direction B (Hytale native + gold) screens: overview KPIs, event log
 * filter chips and rows, building progress and materials, colonist role/health/mood, warehouse,
 * flag editor and city plan markers. No Hytale UI types, so it is unit tested directly.
 */
public final class ColonyUiData {

    private ColonyUiData() {
    }

    private static final DateTimeFormatter HHMM = DateTimeFormatter.ofPattern("HH:mm");

    public static int clampPct(double v) {
        if (Double.isNaN(v)) {
            return 0;
        }
        return (int) Math.round(Math.max(0.0, Math.min(100.0, v)));
    }

    // ------------------------------------------------------------------ icons

    /** Building icon under Common/UI/Custom/HyColonies/Icons (32 px). */
    public static String buildingIcon(BuildingType type) {
        if (type == null) {
            return "Icons/Building_House.png";
        }
        return switch (type) {
            case TOWN_HALL -> "Icons/Building_TownHall.png";
            case HOUSE -> "Icons/Building_House.png";
            case BUILDER_HUT -> "Icons/Building_BuilderHut.png";
            case FARM -> "Icons/Building_Farm.png";
            case LUMBER_CAMP -> "Icons/Building_Lumberjack.png";
            case WAREHOUSE -> "Icons/Building_Warehouse.png";
            case COURIER_HUT -> "Icons/Building_CourierHut.png";
            case TAVERN -> "Icons/Building_Tavern.png";
        };
    }

    /** City plan marker under Common/UI/Custom/HyColonies/Markers (32 px). */
    public static String planMarker(BuildingType type) {
        if (type == null) {
            return "Markers/marker_house_32.png";
        }
        return switch (type) {
            case TOWN_HALL -> "Markers/marker_town_hall_32.png";
            case HOUSE -> "Markers/marker_house_32.png";
            case BUILDER_HUT -> "Markers/marker_builder_hut_32.png";
            case FARM -> "Markers/marker_farm_32.png";
            case LUMBER_CAMP -> "Markers/marker_lumberjack_32.png";
            case WAREHOUSE -> "Markers/marker_warehouse_32.png";
            case COURIER_HUT -> "Markers/marker_courier_hut_32.png";
            case TAVERN -> "Markers/marker_tavern_32.png";
        };
    }

    public static final String COLONY_CENTER_MARKER = "Markers/marker_colony_center_32.png";

    /** Path of a HyColonies UI asset relative to Common/UI/Custom/Pages (where the .ui pages live). */
    public static String fromPages(String hyColoniesRelative) {
        return "../HyColonies/" + hyColoniesRelative;
    }

    /**
     * Path for a texture assigned at runtime with {@code commands.set("...Background", path)}.
     * Unlike a path written inside a .ui file (relative to that file's folder), a value set by command
     * is resolved from the Custom UI root {@code Common/UI/Custom}. Using "../HyColonies/..." there
     * points outside the root and the client draws the missing-texture red X.
     */
    public static String fromUiRoot(String hyColoniesRelative) {
        return "HyColonies/" + hyColoniesRelative;
    }

    // ------------------------------------------------------------------ event log

    /** The five filter chips of the event log page. */
    public enum LogFilter {
        ALL("Todos", "#FilterAll"),
        BUILD("Obras", "#FilterBuild"),
        COLONIST("Colonos", "#FilterColonist"),
        RESOURCE("Recursos", "#FilterResource"),
        ALERT("Alertas", "#FilterAlert");

        private final String label;
        private final String selector;

        LogFilter(String label, String selector) {
            this.label = label;
            this.selector = selector;
        }

        public String getLabel() { return label; }
        public String getSelector() { return selector; }
    }

    /**
     * Chip a log category belongs to:
     * Obras = BUILDING, GROWTH; Colonos = COLONIST, GATHERING; Recursos = WAREHOUSE, REQUEST, TRADE;
     * Alertas = RAID, PERMISSION, SYSTEM.
     */
    public static LogFilter filterOf(ColonyEventCategory category) {
        if (category == null) {
            return LogFilter.ALERT;
        }
        return switch (category) {
            case BUILDING, GROWTH -> LogFilter.BUILD;
            case COLONIST, GATHERING -> LogFilter.COLONIST;
            case WAREHOUSE, REQUEST, TRADE -> LogFilter.RESOURCE;
            case RAID, PERMISSION, SYSTEM -> LogFilter.ALERT;
        };
    }

    public static Set<ColonyEventCategory> categoriesOf(LogFilter filter) {
        EnumSet<ColonyEventCategory> out = EnumSet.noneOf(ColonyEventCategory.class);
        if (filter == null || filter == LogFilter.ALL) {
            out.addAll(EnumSet.allOf(ColonyEventCategory.class));
            return out;
        }
        for (ColonyEventCategory c : ColonyEventCategory.values()) {
            if (filterOf(c) == filter) {
                out.add(c);
            }
        }
        return out;
    }

    /** Newest first, filtered by chip. */
    public static List<ColonyEventEntry> filterLog(ColonyEventLog log, LogFilter filter) {
        List<ColonyEventEntry> out = new ArrayList<>();
        if (log == null) {
            return out;
        }
        Set<ColonyEventCategory> cats = categoriesOf(filter);
        List<ColonyEventEntry> all = log.getEntries();
        for (int i = all.size() - 1; i >= 0; i--) {
            ColonyEventEntry e = all.get(i);
            if (e != null && cats.contains(e.getCategory())) {
                out.add(e);
            }
        }
        return out;
    }

    public static List<ColonyEventEntry> pageOf(List<ColonyEventEntry> entries, int page, int pageSize) {
        int size = Math.max(1, pageSize);
        int pages = ColonyEventLog.pageCount(entries.size(), size);
        int p = Math.max(1, Math.min(page, pages));
        int from = Math.min(entries.size(), (p - 1) * size);
        int to = Math.min(entries.size(), from + size);
        return new ArrayList<>(entries.subList(from, to));
    }

    public record LogRow(String icon, String timestamp, String title, String detail) {
    }

    /** Icon (relative to Common/UI/Custom/HyColonies) for a log entry. Growth milestones use the milestone icon. */
    public static String eventIcon(ColonyEventEntry e) {
        if (e == null) {
            return "Icons/Event_Alert.png";
        }
        if (e.getCategory() == ColonyEventCategory.GROWTH) {
            return "Icons/Event_Milestone.png";
        }
        return switch (filterOf(e.getCategory())) {
            case BUILD -> "Icons/Event_Build.png";
            case COLONIST -> "Icons/Event_Colonist.png";
            case RESOURCE -> "Icons/Event_Resource.png";
            default -> "Icons/Event_Alert.png";
        };
    }

    public static String shortTimestamp(ColonyEventEntry e) {
        if (e == null) {
            return "";
        }
        String s = "Dia " + e.getGameDay();
        if (e.getEpochMillis() > 0) {
            s += " · " + HHMM.format(Instant.ofEpochMilli(e.getEpochMillis()).atZone(ZoneId.systemDefault()));
        }
        return s;
    }

    public static LogRow logRow(ColonyEventEntry e) {
        String title = "[" + e.getCategory().getDisplayName() + "] " + e.getMessage();
        String detail = e.getActorName() != null && !e.getActorName().isBlank() ? "por " + e.getActorName() : "";
        return new LogRow(eventIcon(e), shortTimestamp(e), title, detail);
    }

    // ------------------------------------------------------------------ buildings

    public record MaterialLine(String materialName, int currentQty, int requiredQty, boolean satisfied) {
    }

    /** Active order progress 0..100; 100 when the building is finished and idle, 0 when planned and not started. */
    public static int constructionPct(ColonySite site, ColonyBuilding b) {
        if (b == null) {
            return 0;
        }
        Optional<BuildOrder> order = site == null ? Optional.empty()
                : site.getBuildOrderQueue().getActiveOrderForBuilding(b.getId());
        if (order.isPresent()) {
            return clampPct(order.get().getOverallProgress() * 100.0);
        }
        if (b.getLevel() <= 0) {
            return 0;
        }
        return b.getState() == ColonyBuilding.State.CONSTRUCTING ? 0 : 100;
    }

    public static List<MaterialLine> materials(ColonySite site, ColonyBuilding b) {
        List<MaterialLine> out = new ArrayList<>();
        if (site == null || b == null) {
            return out;
        }
        Optional<BuildOrder> order = site.getBuildOrderQueue().getActiveOrderForBuilding(b.getId());
        if (order.isEmpty()) {
            return out;
        }
        BuildOrder o = order.get();
        for (Map.Entry<String, Integer> e : o.getRequiredMaterials().entrySet()) {
            int req = e.getValue() == null ? 0 : e.getValue();
            int cur = Math.min(req, Math.max(0, o.getDeliveredMaterial(e.getKey())));
            out.add(new MaterialLine(prettyItem(e.getKey()), cur, req, cur >= req));
        }
        return out;
    }

    public static String prettyItem(String itemId) {
        if (itemId == null || itemId.isBlank()) {
            return "?";
        }
        String s = itemId.replace('_', ' ').trim();
        return s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }

    public static String stateLabel(ColonyBuilding b) {
        if (b == null || b.getState() == null) {
            return "";
        }
        return switch (b.getState()) {
            case PLANNED -> "Planejado";
            case CONSTRUCTING -> "Em obra";
            case ACTIVE -> "Ativo";
            case UPGRADING -> "Em melhoria";
            case BLOCKED -> "Bloqueado";
            case DECONSTRUCTING -> "Em demolicao";
        };
    }

    // ------------------------------------------------------------------ colonists

    public static String roleName(ColonistRecord c) {
        if (c == null) {
            return "Colono";
        }
        if (c.getRole() == null) {
            return c.isNativeResident() ? "Morador nativo" : "Sem funcao";
        }
        return ColonistRecord.roleDisplayName(c.getRole());
    }

    /**
     * Placeholder health: colonists have no hit-point stat in the colony data, so health is the food
     * saturation (0..20) as a percentage.
     */
    public static int healthPct(ColonistRecord c) {
        if (c == null) {
            return 0;
        }
        return clampPct(c.getSaturation() / ColonistRecord.MAX_SATURATION * 100.0);
    }

    /**
     * Placeholder mood: 60% happiness (0..10), 25% food saturation (0..20) and 15% housing
     * (has a home: housing level / 4, otherwise 0).
     */
    public static int moodPct(ColonistRecord c) {
        if (c == null) {
            return 0;
        }
        double happy = c.getHappiness() / ColonistRecord.MAX_HAPPINESS;
        double food = c.getSaturation() / ColonistRecord.MAX_SATURATION;
        boolean housed = c.getHomeBuildingId() != null && !c.getHomeBuildingId().isBlank();
        double housing = housed ? Math.max(0.25, Math.min(1.0, c.getHousingLevel() / 4.0)) : 0.0;
        return clampPct((0.60 * happy + 0.25 * food + 0.15 * housing) * 100.0);
    }

    // ------------------------------------------------------------------ overview KPIs

    public record OverviewKpis(int population, int housingSlots, int buildingsActive, int buildingsInProgress,
                               int avgMoodPct, int pendingAlerts) {
        public String populationText() { return population + "/" + housingSlots; }
        public String buildingsText() { return buildingsActive + " / " + buildingsInProgress + " em obra"; }
    }

    public static OverviewKpis kpis(ColonySite site) {
        if (site == null) {
            return new OverviewKpis(0, 0, 0, 0, 0, 0);
        }
        site.ensureBuildingsInitialized();
        site.ensureColonistsInitialized();
                int active = 0;
        int progress = 0;
        for (ColonyBuilding b : site.getBuildings()) {
            if (b == null) {
                continue;
            }
                        boolean busy = b.getState() == ColonyBuilding.State.CONSTRUCTING
                    || b.getState() == ColonyBuilding.State.UPGRADING
                    || b.getState() == ColonyBuilding.State.PLANNED
                    || site.getBuildOrderQueue().getActiveOrderForBuilding(b.getId()).isPresent();
            if (busy) {
                progress++;
            } else if (b.getLevel() > 0) {
                active++;
            }
        }
        int pop = 0;
        int moodSum = 0;
        for (ColonistRecord c : site.getColonists()) {
            if (c != null) {
                pop++;
                moodSum += moodPct(c);
            }
        }
        int alerts = RequestManager.getOpenRequests(site).size();
        for (ColonyBuilding b : site.getBuildings()) {
            if (b != null && (b.getState() == ColonyBuilding.State.BLOCKED || b.getBlockedReason() != null)) {
                alerts++;
            }
        }
        return new OverviewKpis(pop, com.hycolonies.core.housing.PopulationCap.of(site), active, progress, pop == 0 ? 0 : Math.round(moodSum / (float) pop), alerts);
    }

    // ------------------------------------------------------------------ warehouse

    public enum StockCategory {
        ALL("Todos"), CONSTRUCTION("Construção"), FOOD("Alimentos"), TOOLS("Ferramentas"), OTHER("Outros");
        private final String label;
        StockCategory(String label) { this.label = label; }
        public String getLabel() { return label; }
    }

    public static StockCategory categoryOf(String itemId) {
        String s = itemId == null ? "" : itemId.toLowerCase(Locale.ROOT);
        if (s.contains("tool_") || s.contains("weapon") || s.contains("sword") || s.contains("pickaxe")
                || s.contains("hammer") || s.contains("axe") || s.contains("hoe") || s.contains("shovel")) {
            return StockCategory.TOOLS;
        }
        if (s.contains("food") || s.contains("bread") || s.contains("fruit") || s.contains("vegetable")
                || s.contains("meat") || s.contains("fish") || s.contains("wheat") || s.contains("crop")
                || s.contains("berry") || s.contains("apple") || s.contains("seed")) {
            return StockCategory.FOOD;
        }
        if (s.contains("wood") || s.contains("rock") || s.contains("stone") || s.contains("brick")
                || s.contains("plank") || s.contains("trunk") || s.contains("ore") || s.contains("ingot")
                || s.contains("soil") || s.contains("sand") || s.contains("thatch") || s.contains("roof")
                || s.contains("furniture") || s.contains("cloth") || s.contains("fibre") || s.contains("stick")) {
            return StockCategory.CONSTRUCTION;
        }
        return StockCategory.OTHER;
    }

    public record StockLine(String itemId, String displayName, int qty, StockCategory category) {
    }

    public record RequestLine(String requestId, String buildingName, String itemName, int missingQty, int priority) {
    }

    public record CourierLine(String courierName, String state, int queueSize) {
    }

    public record WarehouseView(int usedSlots, int maxSlots, int chests, int totalItems, int pendingStorage,
                                List<StockLine> stock, List<RequestLine> requests, List<CourierLine> couriers) {
        public int capacityPct() {
            return maxSlots <= 0 ? 0 : clampPct(usedSlots * 100.0 / maxSlots);
        }
    }

    public static WarehouseView warehouse(ColonySite site, StockCategory filter) {
        if (site == null) {
            return new WarehouseView(0, 0, 0, 0, 0, List.of(), List.of(), List.of());
        }
        site.ensureBuildingsInitialized();
        Map<String, Integer> merged = new LinkedHashMap<>();
        for (StoredItemEntry e : site.getWarehouseStoredItems()) {
            if (e != null && e.getItemId() != null && e.getQuantity() > 0) {
                merged.merge(e.getItemId(), e.getQuantity(), Integer::sum);
            }
        }
        List<StockLine> stock = new ArrayList<>();
        for (Map.Entry<String, Integer> e : merged.entrySet()) {
            StockCategory cat = categoryOf(e.getKey());
            if (filter == null || filter == StockCategory.ALL || filter == cat) {
                stock.add(new StockLine(e.getKey(), prettyItem(e.getKey()), e.getValue(), cat));
            }
        }
        stock.sort(Comparator.comparingInt(StockLine::qty).reversed().thenComparing(StockLine::displayName));

        List<RequestLine> reqs = new ArrayList<>();
        for (ColonyRequest r : RequestManager.getOpenRequests(site)) {
            String who = r.getRequesterBuildingId() != null
                    ? site.findBuilding(r.getRequesterBuildingId()).map(b -> b.getType().getDisplayName()).orElse(r.getRequesterBuildingId())
                    : (r.getRequesterColonistId() != null
                        ? site.findColonist(r.getRequesterColonistId()).map(ColonistRecord::getName).orElse(r.getRequesterColonistId())
                        : "Colônia");
            String item = r.getDisplayLabel() != null && !r.getDisplayLabel().isBlank() ? r.getDisplayLabel() : prettyItem(r.getItemId());
            reqs.add(new RequestLine(r.getId(), who, item, Math.max(0, r.getRemainingQuantity()), r.getPriority()));
        }

        List<CourierLine> couriers = new ArrayList<>();
        int queue = RequestManager.getWarehouseDeliveryQueue(site).size();
        for (ColonistRecord c : CourierEngine.findActiveCouriers(site)) {
            CourierTaskState t = site.findCourierTask(c.getId()).orElse(null);
            String state = "Livre";
            if (t != null) {
                state = switch (t.getPhase()) {
                    case IDLE -> "Livre";
                    case WALKING_TO_WAREHOUSE -> "Indo ao Armazém";
                    case WALKING_TO_REQUESTER -> "Entregando" + (t.getCarryingItemId() != null
                            ? " " + t.getCarryingQuantity() + "x " + prettyItem(t.getCarryingItemId()) : "");
                };
            }
            couriers.add(new CourierLine(c.getName(), state, queue));
        }
        return new WarehouseView(
                WarehouseStorageService.usedSlotCount(site),
                WarehouseStorageService.totalSlotCapacity(site),
                WarehouseStorageService.countWarehouseChests(site),
                WarehouseStorageService.totalStoredQuantity(site),
                WarehouseStorageService.totalPendingQuantity(site),
                stock, reqs, couriers);
    }

    // ------------------------------------------------------------------ flag editor

    /** Untinted emblem mask for the flag editor, relative to Common/UI/Custom/Pages. */
    public static String emblemMaskFromPages(EmblemPattern p) {
        // Runtime set: resolved from Common/UI/Custom, so include the Pages/ folder.
        return "Pages/" + FlagAssets.uiEmblemPath(new ColonyFlag(ColonyColor.WHITE, p == null ? EmblemPattern.PLAIN : p,
                ColonyColor.WHITE, ColonyColor.WHITE));
    }

    public record FlagDraft(EmblemPattern pattern, ColonyColor color, ColonyColor primary, ColonyColor secondary) {
        public static FlagDraft of(ColonyFlag f) {
            return new FlagDraft(f.getPattern(), f.getColor(), f.getPrimary(), f.getSecondary());
        }

        public boolean differsFrom(ColonyFlag f) {
            return f.getPattern() != pattern || f.getColor() != color || f.getPrimary() != primary || f.getSecondary() != secondary;
        }
    }

    // ------------------------------------------------------------------ roles helper (kept for tests)
    public static boolean isCourier(ColonistRecord c) {
        return c != null && c.getRole() == WorkerRole.COURIER;
    }
}
