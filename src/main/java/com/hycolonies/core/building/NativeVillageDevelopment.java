package com.hycolonies.core.building;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.SiteOriginType;
import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.growth.NpcGrowthGovernor;
import com.hycolonies.core.growth.PlayerProgressBenchmark;

import java.util.ArrayList;
import java.util.Map;
import java.util.List;
import java.util.Optional;

/**
 * Makes NPC cities (native villages and revived ruins that became colonies) physically develop:
 * they start with their Town Hall under construction, get a Builder colonist, and queue further
 * buildings over time, all built at the slow {@link BuilderPace}. NPC cities respect the hidden
 * growth governor: while stagnant they only finish their starter layout and never upgrade.
 */
public final class NativeVillageDevelopment {

    public static final String WAITING_FOR_TOWN_HALL = "Aguardando a Prefeitura ficar pronta";

    private NativeVillageDevelopment() {
    }

    private static final Map<String, Long> physicallyBuiltDay = new java.util.concurrent.ConcurrentHashMap<>();

    /** Marks that the physical Builder worked on this site on {@code day} (daily simulation then skips it). */
    public static void markPhysicallyBuilt(ColonySite site, long day) {
        if (site != null) {
            physicallyBuiltDay.put(site.getId(), day);
        }
    }

    static boolean wasPhysicallyBuiltRecently(ColonySite site, long day) {
        Long d = physicallyBuiltDay.get(site.getId());
        return d != null && d == day;
    }

    public static boolean isNpcSettlement(ColonySite site) {
        return site != null
                && site.getOriginType() != SiteOriginType.PLAYER_COLONY
                && site.getStage() != null
                && site.getStage().isActiveSettlement();
    }

    public static boolean townHallReady(ColonySite site) {
        return site != null && site.getTownHallLevel() >= 1;
    }

    public static boolean isTownHallOrder(ColonySite site, BuildOrder order) {
        if (site == null || order == null) {
            return false;
        }
        return site.findBuilding(order.getBuildingId())
                .map(b -> b.getType() == BuildingType.TOWN_HALL)
                .orElse(false);
    }

    /**
     * Highest priority workable order. Until the Town Hall reaches level 1, only Town Hall orders
     * are workable; other orders stay queued with "Aguardando a Prefeitura ficar pronta".
     */
    public static Optional<BuildOrder> nextWorkableOrder(ColonySite site) {
        if (site == null) {
            return Optional.empty();
        }
        // Gate applies to NPC settlements (always seeded with a Town Hall) and to any colony that
        // already has a Town Hall under construction. A player colony without a Town Hall is not gated.
        boolean gated = isNpcSettlement(site) || site.findTownHall().isPresent();
        boolean ready = !gated || townHallReady(site);
        BuildOrder best = null;
        for (BuildOrder o : site.getBuildOrderQueue().getActiveOrders()) {
            boolean th = isTownHallOrder(site, o);
            if (!ready && !th) {
                if (!WAITING_FOR_TOWN_HALL.equals(o.getBlockedReason())) {
                    o.setBlockedReason(WAITING_FOR_TOWN_HALL);
                }
                continue;
            }
            if (WAITING_FOR_TOWN_HALL.equals(o.getBlockedReason())) {
                o.setBlockedReason(null);
            }
            if (best == null
                    || (th && !isTownHallOrder(site, best))
                    || (th == isTownHallOrder(site, best) && o.getPriority() > best.getPriority())) {
                best = o;
            }
        }
        return Optional.ofNullable(best);
    }

    /** Ensures the NPC settlement has a BUILDER colonist (reassigns a non-guard if needed). */
    public static boolean ensureBuilder(ColonySite site) {
        if (site == null) {
            return false;
        }
        site.ensureColonistsInitialized();
        for (ColonistRecord c : site.getColonists()) {
            if (c != null && c.getRole() == WorkerRole.BUILDER) {
                return true;
            }
        }
        ColonistRecord pick = null;
        for (ColonistRecord c : site.getColonists()) {
            if (c == null) {
                continue;
            }
            if (c.getRole() != WorkerRole.GUARD) {
                pick = c;
                break;
            }
            if (pick == null) {
                pick = c;
            }
        }
        if (pick == null) {
            return false;
        }
        pick.setRole(WorkerRole.BUILDER);
        return true;
    }

    private static boolean hasType(ColonySite site, BuildingType type) {
        for (ColonyBuilding b : site.getBuildings()) {
            if (b != null && b.getType() == type) {
                return true;
            }
        }
        return false;
    }

    private static int countType(ColonySite site, BuildingType type) {
        int n = 0;
        for (ColonyBuilding b : site.getBuildings()) {
            if (b != null && b.getType() == type) {
                n++;
            }
        }
        return n;
    }

    /** Seeds the Town Hall (level 0, under construction) for an NPC settlement that has none. */
    public static boolean seedTownHall(ColonySite site, long currentDay) {
        if (!isNpcSettlement(site) || site.findTownHall().isPresent()) {
            return false;
        }
        ensureBuilder(site);
        BuildingBlueprint bp = BlueprintRegistry.getInstance().getDefault(BuildingType.TOWN_HALL);
        int[] anchor = findAnchor(site, bp, site.getX(), site.getZ());
        BuildingManager.ActionResult r = BuildingManager.placeBuilding(
                site, BuildingType.TOWN_HALL, bp.getVariantId(),
                anchor[0], site.getY(), anchor[1], 0, false, currentDay);
        return r.success();
    }

    /**
     * Foundation of a player colony using blueprints (replaces the old procedural
     * {@code SettlementBuilder.materializeColonyNow}): the Town Hall is created as a level-0
     * construction site, like {@link #seedTownHall} does for NPC villages, plus the Builder's Hut as a
     * second construction site, and one colonist becomes the Builder. The Builder does not need a
     * finished hut: {@code PhysicalBuilderEngine} only uses a finished Builder's Hut as its safe spot
     * and otherwise falls back to the Town Hall site, and the daily simulation advances orders without
     * any hut. The Town Hall (priority 100) is raised first, then the Builder's Hut (priority 90).
     * Idempotent: existing Town Hall / Builder's Hut are kept.
     */
    public static boolean seedPlayerColonyFoundation(ColonySite site, long currentDay) {
        if (site == null || site.getOriginType() != SiteOriginType.PLAYER_COLONY) {
            return false;
        }
        site.ensureBuildingsInitialized();
        boolean changed = false;
        ensureBuilder(site);
        if (site.findTownHall().isEmpty()) {
            BuildingBlueprint thBp = BlueprintRegistry.getInstance().getDefault(BuildingType.TOWN_HALL);
            int[] anchor = findAnchor(site, thBp, site.getX(), site.getZ());
            BuildingManager.ActionResult r = BuildingManager.placeBuilding(
                    site, BuildingType.TOWN_HALL, thBp.getVariantId(),
                    anchor[0], site.getY(), anchor[1], 0, false, currentDay);
            changed |= r.success();
        }
        if (!hasType(site, BuildingType.BUILDER_HUT)) {
            BuildingBlueprint hutBp = BlueprintRegistry.getInstance().getDefault(BuildingType.BUILDER_HUT);
            int[] slot = slotFor(site, BuildingType.BUILDER_HUT, 1);
            int[] anchor = findAnchor(site, hutBp, slot[0], slot[1]);
            BuildingManager.ActionResult r = BuildingManager.placeBuilding(
                    site, BuildingType.BUILDER_HUT, hutBp.getVariantId(),
                    anchor[0], site.getY(), anchor[1], 0, false, currentDay);
            changed |= r.success();
        }
        return changed;
    }

    /**
     * Called by the proximity coordinator when a player is near a site, before any daily tick:
     * an NPC settlement without buildings gets its Town Hall as a level-0 construction site.
     * Never places procedural blocks. Returns true if the Town Hall was seeded.
     */
    public static boolean prepareOnDiscovery(ColonySite site, long currentDay) {
        if (!isNpcSettlement(site)) {
            return false;
        }
        site.ensureBuildingsInitialized();
        if (!site.getBuildings().isEmpty()) {
            return false;
        }
        return seedTownHall(site, currentDay);
    }

    /** Seeds all NPC settlements in the registry (used on load and after bootstrap). */
    public static int seedAll(ColonyWorldRegistry registry) {
        if (registry == null) {
            return 0;
        }
        int n = 0;
        for (ColonySite site : registry.getSites()) {
            if (isNpcSettlement(site)) {
                ensureBuilder(site);
                if (seedTownHall(site, registry.getCurrentDay())) {
                    n++;
                }
            }
        }
        return n;
    }

    private static int[] findAnchor(ColonySite site, BuildingBlueprint bp, int cx, int cz) {
        for (int radius = 0; radius <= 48; radius += 2) {
            for (int dx = -radius; dx <= radius; dx += 2) {
                for (int dz = -radius; dz <= radius; dz += 2) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                        continue;
                    }
                    int x = cx + dx;
                    int z = cz + dz;
                    FootprintBox box = bp.footprintBounds(x, site.getY(), z, 0);
                    if (BuildingManager.findOverlappingBuilding(site, box, null).isEmpty()) {
                        return new int[]{x, z};
                    }
                }
            }
        }
        return new int[]{cx, cz};
    }

    private static BuildingType specializationBuilding(ColonySpecialization spec) {
        if (spec == ColonySpecialization.LOGGING) {
            return BuildingType.LUMBER_CAMP;
        }
        return BuildingType.FARM;
    }

    /** Starter layout order for an NPC settlement. */
    private static List<BuildingType> plan(ColonySite site) {
        List<BuildingType> plan = new ArrayList<>();
        plan.add(BuildingType.BUILDER_HUT);
        plan.add(BuildingType.HOUSE);
        plan.add(specializationBuilding(site.getSpecialization()));
        plan.add(BuildingType.WAREHOUSE);
        plan.add(BuildingType.HOUSE);
        return plan;
    }

    private static boolean hasActiveOrders(ColonySite site) {
        return !site.getBuildOrderQueue().getActiveOrders().isEmpty();
    }

    /** Queues the next starter building when nothing is under construction. */
    public static boolean queueNextBuilding(ColonyWorldRegistry registry, ColonySite site, NpcGrowthGovernor governor) {
        if (!isNpcSettlement(site) || !townHallReady(site) || hasActiveOrders(site)) {
            return false;
        }
        List<BuildingType> plan = plan(site);
        java.util.Map<BuildingType, Integer> wanted = new java.util.EnumMap<>(BuildingType.class);
        java.util.Map<BuildingType, Integer> seen = new java.util.EnumMap<>(BuildingType.class);
        for (BuildingType t : plan) {
            wanted.merge(t, 1, Integer::sum);
        }
        for (BuildingType t : plan) {
            int already = countType(site, t);
            int idx = seen.merge(t, 1, Integer::sum);
            if (already >= idx) {
                continue;
            }
            // Hidden cap: a stagnant NPC city does not expand beyond its starter layout.
            boolean stagnant = governor != null && registry != null
                    && PlayerProgressBenchmark.isNpcCity(site) && governor.isStagnant(registry, site);
            if (stagnant && already >= 1 && t == BuildingType.HOUSE && idx > 1) {
                return false;
            }
            BuildingBlueprint bp = BlueprintRegistry.getInstance().getDefault(t);
            int[] slot = slotFor(site, t, idx);
            int[] anchor = findAnchor(site, bp, slot[0], slot[1]);
            BuildingManager.ActionResult r = BuildingManager.placeBuilding(
                    site, t, bp.getVariantId(), anchor[0], site.getY(), anchor[1], 0, false,
                    registry != null ? registry.getCurrentDay() : 0L);
            if (r.success()) {
                return true;
            }
        }
        // NPC cities only build their starter layout by themselves; upgrades stay with the
        // City Cane / hidden governor flow, keeping NPC cities anchored to player progress.
        return false;
    }

    private static int[] slotFor(ColonySite site, BuildingType t, int idx) {
        int x = site.getX();
        int z = site.getZ();
        return switch (t) {
            case BUILDER_HUT -> new int[]{x + 16, z};
            case HOUSE -> idx <= 1 ? new int[]{x - 16, z} : new int[]{x - 16, z + 16};
            case FARM, LUMBER_CAMP -> new int[]{x, z + 17};
            case WAREHOUSE -> new int[]{x, z - 17};
            default -> new int[]{x + 16, z + 16};
        };
    }

    /**
     * Daily simulation step for one site: seed, queue, and advance the workable order by the
     * number of blocks a Builder places in one in-game day at the current pace.
     */
    public static void tickDaily(ColonyWorldRegistry registry, ColonySite site, NpcGrowthGovernor governor) {
        if (site == null) {
            return;
        }
        if (isNpcSettlement(site)) {
            ensureBuilder(site);
            seedTownHall(site, registry != null ? registry.getCurrentDay() : 0L);
            queueNextBuilding(registry, site, governor);
        }
        long day = registry != null ? registry.getCurrentDay() : 0L;
        if (!wasPhysicallyBuiltRecently(site, day)) {
            BuildingManager.tickDailyBuildOrdersPaced(site, day);
        }
    }
}
