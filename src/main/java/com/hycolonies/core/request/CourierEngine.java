package com.hycolonies.core.request;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.JobDefinition;
import com.hycolonies.core.colonist.ColonistProgression;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.movement.BuildingEntrances;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Physical & simulated Courier delivery engine.
 * <p>
 * Near players: each Courier assigned to a {@link BuildingType#COURIER_HUT} claims open
 * {@link ResolverType#WAREHOUSE} requests, walks to the Warehouse entrance using
 * {@code NativeColonistWalker + RoadRoutePlanner}, picks up items into their personal
 * {@link com.hycolonies.core.colonist.ColonistInventory}, walks to the requester's building,
 * and delivers the items.
 * <p>
 * Away from players (simulation fallback): {@link #tickSimulationDay} fulfills up to
 * {@code baseDeliveries + hutLevel} deliveries per active Courier per game day.
 */
public final class CourierEngine {

    public static final double INTERACT_REACH_BLOCKS = 3.2;
    public static final int DEFAULT_BASE_DELIVERIES_PER_DAY = 2;

    private CourierEngine() {
    }

    public interface CourierNpcMotor {
        boolean isCourierNpcLoaded(ColonySite site, ColonistRecord courier);

        /**
         * Advances the courier NPC toward (destX, destY, destZ).
         * @return {@code true} when the courier has arrived within {@code reach}.
         */
        boolean moveCourierTo(ColonySite site, ColonistRecord courier, double destX, double destY, double destZ, double reach);
    }

    public record TickSummary(int activeCouriers, int pickupsCompleted, int deliveriesCompleted, Set<String> busyCourierIds) {
    }

    /**
     * Couriers supported by a single Courier's Hut: one at every completed level.
     */
    public static int maxCouriersForLevel(int level) {
        return JobDefinition.forBuilding(BuildingType.COURIER_HUT).orElseThrow().slotsForLevel(level);
    }

    /**
     * Associates active couriers with completed warehouses, in order, up to {@code 2 * level}
     * couriers per warehouse. Association is not a job: it never changes a courier's workplace.
     * Key: courier id. Couriers beyond the combined warehouse capacity are not associated.
     */
    public static java.util.Map<String, ColonyBuilding> warehouseAssociations(ColonySite site) {
        java.util.Map<String, ColonyBuilding> out = new java.util.LinkedHashMap<>();
        if (site == null) {
            return out;
        }
        List<ColonistRecord> couriers = findActiveCouriers(site);
        int next = 0;
        for (ColonyBuilding b : site.getBuildings()) {
            if (b == null || b.getType() != BuildingType.WAREHOUSE || b.getLevel() <= 0) {
                continue;
            }
            int limit = JobDefinition.warehouseCourierAssociations(b.getLevel());
            for (int i = 0; i < limit && next < couriers.size(); i++) {
                out.put(couriers.get(next++).getId(), b);
            }
        }
        return out;
    }

    /**
     * Total courier worker capacity across all active Courier's Huts in {@code site}.
     */
    public static int totalCourierCapacity(ColonySite site) {
        if (site == null) {
            return 0;
        }
        int total = 0;
        for (ColonyBuilding b : site.getBuildings()) {
            if (b != null && b.getType() == BuildingType.COURIER_HUT && b.getLevel() > 0) {
                total += maxCouriersForLevel(b.getLevel());
            }
        }
        return total;
    }

    /**
     * Finds all colonists acting as Couriers in {@code site}, prioritizing those assigned to a Courier's Hut.
     */
    public static List<ColonistRecord> findActiveCouriers(ColonySite site) {
        if (site == null) {
            return List.of();
        }
        List<ColonistRecord> assigned = new ArrayList<>();
        List<ColonistRecord> roleFallback = new ArrayList<>();
        for (ColonistRecord c : site.getColonists()) {
            if (c == null) {
                continue;
            }
            if (c.getWorkBuildingId() != null) {
                Optional<ColonyBuilding> wb = site.findBuilding(c.getWorkBuildingId());
                if (wb.isPresent() && wb.get().getType() == BuildingType.COURIER_HUT && wb.get().getLevel() > 0) {
                    assigned.add(c);
                    continue;
                }
            }
            if (c.getRole() == WorkerRole.COURIER) {
                roleFallback.add(c);
            }
        }
        if (!assigned.isEmpty()) {
            return assigned;
        }
        // Only allow unassigned COURIER role fallback if the colony actually has a Courier's Hut
        if (totalCourierCapacity(site) > 0) {
            int cap = totalCourierCapacity(site);
            return roleFallback.subList(0, Math.min(cap, roleFallback.size()));
        }
        return List.of();
    }

    /**
     * Physical tick executed when a player is near {@code site}.
     */
    public static TickSummary tickPhysical(
            ColonySite site,
            long currentDay,
            CourierNpcMotor motor,
            WarehouseChestAccessor chestAccessor
    ) {
        if (site == null || motor == null) {
            return new TickSummary(0, 0, 0, Set.of());
        }
        WarehouseChestAccessor accessor = chestAccessor != null ? chestAccessor : WarehouseChestAccessor.SIMULATION;
        List<ColonistRecord> couriers = findActiveCouriers(site);
        if (couriers.isEmpty()) {
            return new TickSummary(0, 0, 0, Set.of());
        }

        java.util.Map<String, ColonyBuilding> associations = warehouseAssociations(site);
        int pickups = 0;
        int deliveries = 0;
        Set<String> busy = new HashSet<>();

        for (ColonistRecord courier : couriers) {
            if (!motor.isCourierNpcLoaded(site, courier)) {
                continue;
            }
            // A courier already carrying out a task finishes it at the primary warehouse if needed.
            Optional<ColonyBuilding> warehouseOpt = Optional.ofNullable(associations.get(courier.getId()))
                    .or(() -> findPrimaryWarehouse(site));
            boolean associated = associations.containsKey(courier.getId());
            CourierTaskState task = site.getOrCreateCourierTask(courier.getId());

            // Validate existing task
            ColonyRequest activeReq = null;
            if (task.isBusy()) {
                activeReq = site.findRequest(task.getRequestId()).orElse(null);
                if (activeReq == null || activeReq.isTerminal()) {
                    // Return any carried items to warehouse if request was cancelled
                    if (task.getCarryingQuantity() > 0 && task.getCarryingItemId() != null) {
                        int removed = courier.getInventory().removeItem(task.getCarryingItemId(), task.getCarryingQuantity());
                        if (removed > 0) {
                            accessor.deposit(site, List.of(new com.hycolonies.core.building.StoredItemEntry(
                                    task.getCarryingItemId(), removed)));
                        }
                    }
                    task.reset();
                    activeReq = null;
                }
            }

            // Claim next Warehouse request if idle
            if (activeReq == null) {
                List<ColonyRequest> queue = RequestManager.getWarehouseDeliveryQueue(site);
                if (queue.isEmpty() || warehouseOpt.isEmpty() || !associated) {
                    continue;
                }
                activeReq = queue.get(0);
                activeReq.setAssignedCourierId(courier.getId());
                activeReq.setState(RequestState.IN_PROGRESS);
                activeReq.setUpdatedDay(currentDay);
                activeReq.setNote("Entregador " + courier.getName() + " indo ao Armazém");
                task.setRequestId(activeReq.getId());
                task.setPhase(CourierTaskState.Phase.WALKING_TO_WAREHOUSE);
                task.setCarryingItemId(null);
                task.setCarryingQuantity(0);
            }

            busy.add(courier.getId());

            if (task.getPhase() == CourierTaskState.Phase.WALKING_TO_WAREHOUSE) {
                if (warehouseOpt.isEmpty()) {
                    releaseRequestBackToWarehouse(activeReq, task, currentDay, "Sem Armazém disponível");
                    continue;
                }
                int[] whPoint = BuildingEntrances.entranceOutside(warehouseOpt.get());
                boolean arrived = motor.moveCourierTo(
                        site, courier, whPoint[0] + 0.5, whPoint[1], whPoint[2] + 0.5, INTERACT_REACH_BLOCKS);
                if (arrived) {
                    int needed = activeReq.getRemainingQuantity();
                    int withdrawn = accessor.withdraw(site, activeReq.getItemId(), needed);
                    if (withdrawn <= 0) {
                        // Stock disappeared; re-queue so resolver can re-evaluate (maybe Player now)
                        activeReq.setAssignedCourierId(null);
                        activeReq.setState(RequestState.CREATED);
                        activeReq.setResolverType(ResolverType.NONE);
                        activeReq.setUpdatedDay(currentDay);
                        task.reset();
                        continue;
                    }
                    int overflow = courier.getInventory().addItem(activeReq.getItemId(), withdrawn);
                    int carried = withdrawn - overflow;
                    if (overflow > 0) {
                        accessor.deposit(site, List.of(new com.hycolonies.core.building.StoredItemEntry(
                                activeReq.getItemId(), overflow)));
                    }
                    if (carried <= 0) {
                        releaseRequestBackToWarehouse(activeReq, task, currentDay, "Inventario do Entregador cheio");
                        continue;
                    }
                    task.setCarryingItemId(activeReq.getItemId());
                    task.setCarryingQuantity(carried);
                    task.setPhase(CourierTaskState.Phase.WALKING_TO_REQUESTER);
                    activeReq.setNote("Entregador " + courier.getName() + " levando " + carried + "x " + activeReq.getItemId());
                    pickups++;
                }
            } else if (task.getPhase() == CourierTaskState.Phase.WALKING_TO_REQUESTER) {
                int[] targetPoint = resolveDeliveryDestination(site, activeReq);
                boolean arrived = motor.moveCourierTo(
                        site, courier, targetPoint[0] + 0.5, targetPoint[1], targetPoint[2] + 0.5, INTERACT_REACH_BLOCKS);
                if (arrived) {
                    String itemId = task.getCarryingItemId() != null ? task.getCarryingItemId() : activeReq.getItemId();
                    int toDeliver = Math.min(task.getCarryingQuantity(), courier.getInventory().countItem(itemId));
                    if (toDeliver <= 0) {
                        toDeliver = task.getCarryingQuantity();
                    }
                    courier.getInventory().removeItem(itemId, toDeliver);
                    RequestManager.deliverDirectly(
                            site, activeReq, toDeliver, ResolverType.WAREHOUSE, courier.getId(), currentDay);
                    if (activeReq.isOpen()) {
                        // Partial delivery; re-open remainder for another trip
                        activeReq.setAssignedCourierId(null);
                        activeReq.setState(RequestState.CREATED);
                    }
                    ColonistProgression.awardWorkXp(courier, 4.0 + Math.min(8.0, toDeliver * 0.25));
                    task.reset();
                    deliveries++;
                }
            }
        }
        return new TickSummary(couriers.size(), pickups, deliveries, busy);
    }

    /**
     * Simulation fallback executed during daily ticks when no player is near the colony.
     */
    public static int tickSimulationDay(ColonySite site, long currentDay, int baseDeliveriesPerDay) {
        if (site == null) {
            return 0;
        }
        List<ColonistRecord> couriers = findActiveCouriers(site);
        if (couriers.isEmpty() || findPrimaryWarehouse(site).isEmpty()) {
            return 0;
        }
        int base = Math.max(1, baseDeliveriesPerDay);
        int completed = 0;
        java.util.Map<String, ColonyBuilding> associations = warehouseAssociations(site);

        for (ColonistRecord courier : couriers) {
            if (!associations.containsKey(courier.getId())) {
                continue;
            }
            int hutLevel = Math.max(1, courier.getWorkBuildingLevel());
            int budget = base + hutLevel;
            for (int trip = 0; trip < budget; trip++) {
                List<ColonyRequest> queue = RequestManager.getWarehouseDeliveryQueue(site);
                if (queue.isEmpty()) {
                    break;
                }
                ColonyRequest req = queue.get(0);
                int needed = req.getRemainingQuantity();
                int withdrawn = WarehouseChestAccessor.SIMULATION.withdraw(site, req.getItemId(), needed);
                if (withdrawn <= 0) {
                    req.setState(RequestState.CREATED);
                    req.setResolverType(ResolverType.NONE);
                    req.setAssignedCourierId(null);
                    break;
                }
                RequestManager.deliverDirectly(site, req, withdrawn, ResolverType.WAREHOUSE, courier.getId(), currentDay);
                if (req.isOpen()) {
                    req.setAssignedCourierId(null);
                    req.setState(RequestState.CREATED);
                }
                ColonistProgression.awardWorkXp(courier, 3.0);
                completed++;
            }
        }
        return completed;
    }

    private static void releaseRequestBackToWarehouse(
            ColonyRequest req,
            CourierTaskState task,
            long currentDay,
            String note
    ) {
        req.setAssignedCourierId(null);
        req.setState(RequestState.ASSIGNED);
        req.setUpdatedDay(currentDay);
        req.setNote(note);
        task.reset();
    }

    private static Optional<ColonyBuilding> findPrimaryWarehouse(ColonySite site) {
        for (ColonyBuilding b : site.getBuildings()) {
            if (b != null && b.getType() == BuildingType.WAREHOUSE && b.getLevel() > 0) {
                return Optional.of(b);
            }
        }
        return Optional.empty();
    }

    private static int[] resolveDeliveryDestination(ColonySite site, ColonyRequest req) {
        if (req.getRequesterBuildingId() != null) {
            Optional<ColonyBuilding> b = site.findBuilding(req.getRequesterBuildingId());
            if (b.isPresent()) {
                return BuildingEntrances.entranceOutside(b.get());
            }
        }
        if (req.getRequesterColonistId() != null) {
            Optional<ColonistRecord> c = site.findColonist(req.getRequesterColonistId());
            if (c.isPresent() && c.get().getWorkBuildingId() != null) {
                Optional<ColonyBuilding> wb = site.findBuilding(c.get().getWorkBuildingId());
                if (wb.isPresent()) {
                    return BuildingEntrances.entranceOutside(wb.get());
                }
            }
        }
        return new int[]{site.getX(), site.getY(), site.getZ()};
    }
}
