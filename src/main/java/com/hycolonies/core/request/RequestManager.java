package com.hycolonies.core.request;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.building.BuildOrder;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.NativeVillageDevelopment;
import com.hycolonies.core.colonist.ColonistRecord;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Asynchronous MineColonies-inspired Request System with ordered resolvers:
 * <ol>
 *   <li>NPC village auto-resolver (abstract, no player involvement)</li>
 *   <li>Self-inventory resolver (requester already holds the item)</li>
 *   <li>Warehouse resolver (available in real or simulated Warehouse chests -> Courier queue)</li>
 *   <li>Crafter resolver (pluggable {@link CrafterProvider}, stubbed in Phase 1)</li>
 *   <li>Player resolver (open request displayed in Clipboard / Resource Scroll and colonist bubble)</li>
 * </ol>
 */
public final class RequestManager {

    private static volatile CrafterProvider crafterProvider = CrafterProvider.NO_OP;

    private RequestManager() {
    }

    public static void setCrafterProvider(CrafterProvider provider) {
        crafterProvider = provider != null ? provider : CrafterProvider.NO_OP;
    }

    public static CrafterProvider getCrafterProvider() {
        return crafterProvider;
    }

    /**
     * Opens a new request (or returns an existing identical open request to prevent duplicates).
     */
    public static ColonyRequest createRequest(
            ColonySite site,
            ColonyRequest.RequesterType requesterType,
            String requesterId,
            String requesterBuildingId,
            String requesterColonistId,
            RequestCategory category,
            String itemId,
            int quantity,
            int priority,
            long currentDay,
            String parentRequestId
    ) {
        Objects.requireNonNull(site, "site");
        Objects.requireNonNull(itemId, "itemId");
        int qty = Math.max(1, quantity);

        // Deduplicate open requests for the same requester + category + item
        for (ColonyRequest existing : site.getRequests()) {
            if (existing.isOpen()
                    && existing.getRequesterType() == requesterType
                    && Objects.equals(existing.getRequesterId(), requesterId)
                    && existing.getCategory() == category
                    && itemId.equalsIgnoreCase(existing.getItemId())) {
                return existing;
            }
        }

        String reqId = site.nextRequestId();
        ColonyRequest req = new ColonyRequest(
                reqId,
                site.getId(),
                requesterType,
                requesterId,
                requesterBuildingId,
                requesterColonistId,
                category,
                itemId,
                qty,
                priority,
                currentDay
        );
        req.setParentRequestId(parentRequestId);
        site.addRequest(req);
        return req;
    }

    /**
     * Runs the ordered resolver chain over all open requests in {@code site}.
     * Also re-evaluates {@code PLAYER}-assigned requests in case the Warehouse now has stock!
     *
     * @return number of requests whose state or resolver changed.
     */
    public static int resolveAll(ColonySite site, long currentDay, WarehouseChestAccessor chestAccessor) {
        if (site == null) {
            return 0;
        }
        WarehouseChestAccessor accessor = chestAccessor != null ? chestAccessor : WarehouseChestAccessor.SIMULATION;
        boolean npcVillage = NativeVillageDevelopment.isNpcSettlement(site);
        int changed = 0;

        for (ColonyRequest req : site.getRequests()) {
            req.ensureInitialized();
            if (!req.isOpen()) {
                continue;
            }
            // In-progress courier deliveries are already being executed
            if (req.getState() == RequestState.IN_PROGRESS) {
                continue;
            }

            // 0. NPC villages auto-resolve abstractly (no player involvement)
            if (npcVillage) {
                deliverDirectly(site, req, req.getRemainingQuantity(), ResolverType.NPC_AUTO, "npc-auto", currentDay);
                changed++;
                continue;
            }

            // 1. Own inventory resolver
            if (tryResolveFromSelfInventory(site, req, currentDay)) {
                changed++;
                continue;
            }

            // 2. Warehouse resolver (checks real chests if near player, else simulated warehouse items)
            int available = accessor.countAvailable(site, req.getItemId());
            if (available > 0) {
                boolean wasNotWarehouse = req.getResolverType() != ResolverType.WAREHOUSE
                        || req.getState() != RequestState.ASSIGNED;
                req.setResolverType(ResolverType.WAREHOUSE);
                req.setResolverId("warehouse");
                req.setState(RequestState.ASSIGNED);
                req.setUpdatedDay(currentDay);
                req.setNote(available >= req.getRemainingQuantity()
                        ? "Disponível no Armazém (aguardando Entregador)"
                        : "Parcialmente disponível no Armazém (" + available + "/" + req.getRemainingQuantity() + ")");
                if (wasNotWarehouse) {
                    changed++;
                }
                continue;
            }

            // 3. Crafter resolver (stub interface for Phase 3)
            CrafterProvider crafter = crafterProvider;
            if (crafter != null && crafter.canCraft(site, req.getItemId())) {
                String crafterId = crafter.assignCraftOrder(site, req, currentDay);
                if (crafterId != null && !crafterId.isBlank()) {
                    boolean wasNotCrafter = req.getResolverType() != ResolverType.CRAFTER
                            || req.getState() != RequestState.ASSIGNED;
                    req.setResolverType(ResolverType.CRAFTER);
                    req.setResolverId(crafterId);
                    req.setState(RequestState.ASSIGNED);
                    req.setUpdatedDay(currentDay);
                    req.setNote("Encaminhado ao artesao " + crafterId);
                    if (wasNotCrafter) {
                        changed++;
                    }
                    continue;
                }
            }

            // 4. Player resolver (fallback: shown as open request for the player)
            boolean wasNotPlayer = req.getResolverType() != ResolverType.PLAYER
                    || req.getState() != RequestState.ASSIGNED;
            req.setResolverType(ResolverType.PLAYER);
            req.setResolverId("player");
            req.setState(RequestState.ASSIGNED);
            req.setUpdatedDay(currentDay);
            req.setNote("Aguardando o jogador fornecer " + req.getRemainingQuantity() + "x " + req.getItemId());
            if (wasNotPlayer) {
                changed++;
            }
        }
        return changed;
    }

    private static boolean tryResolveFromSelfInventory(ColonySite site, ColonyRequest req, long currentDay) {
        if (req.getCategory() == RequestCategory.MINIMUM_STOCK) {
            return false;
        }
        String colonistId = req.getRequesterColonistId();
        if (colonistId == null || colonistId.isBlank()) {
            return false;
        }
        Optional<ColonistRecord> opt = site.findColonist(colonistId);
        if (opt.isEmpty()) {
            return false;
        }
        ColonistRecord colonist = opt.get();
        int needed = req.getRemainingQuantity();
        if (colonist.getInventory().hasItem(req.getItemId(), needed)) {
            req.setResolverType(ResolverType.SELF_INVENTORY);
            req.setResolverId(colonist.getId());
            req.setNote("Já disponível no inventario do colono");
            // If this is a build order request, credit the order's delivered materials too
            creditBuildOrderIfApplicable(site, req, needed);
            req.recordDelivery(needed, currentDay);
            return true;
        }
        return false;
    }

    /**
     * Fulfills an open request directly on behalf of the player (e.g., via command or UI).
     */
    public static boolean fulfillByPlayer(ColonySite site, String requestId, int quantity, long currentDay) {
        if (site == null || requestId == null || requestId.isBlank()) {
            return false;
        }
        Optional<ColonyRequest> opt = site.findRequest(requestId);
        if (opt.isEmpty() || !opt.get().isOpen()) {
            return false;
        }
        ColonyRequest req = opt.get();
        int deliver = quantity <= 0 ? req.getRemainingQuantity() : Math.min(quantity, req.getRemainingQuantity());
        if (deliver <= 0) {
            return false;
        }
        deliverDirectly(site, req, deliver, ResolverType.PLAYER, "player", currentDay);
        return true;
    }

    /**
     * Delivers {@code amount} items to the request's target (colonist inventory, building stock, or build order)
     * and advances the request state.
     */
    public static void deliverDirectly(
            ColonySite site,
            ColonyRequest req,
            int amount,
            ResolverType resolverType,
            String resolverId,
            long currentDay
    ) {
        if (site == null || req == null || amount <= 0) {
            return;
        }
        req.setResolverType(resolverType);
        req.setResolverId(resolverId);

        if (req.getCategory() == RequestCategory.MINIMUM_STOCK && req.getRequesterBuildingId() != null) {
            site.findBuilding(req.getRequesterBuildingId())
                    .ifPresent(b -> b.addBuildingStock(req.getItemId(), amount));
        } else if (req.getRequesterType() == ColonyRequest.RequesterType.BUILD_ORDER) {
            creditBuildOrderIfApplicable(site, req, amount);
            if (req.getRequesterColonistId() != null) {
                site.findColonist(req.getRequesterColonistId())
                        .ifPresent(c -> c.getInventory().addItem(req.getItemId(), amount));
            }
        } else if (req.getRequesterColonistId() != null) {
            site.findColonist(req.getRequesterColonistId())
                    .ifPresent(c -> c.getInventory().addItem(req.getItemId(), amount));
        } else if (req.getRequesterBuildingId() != null) {
            site.findBuilding(req.getRequesterBuildingId())
                    .ifPresent(b -> b.addBuildingStock(req.getItemId(), amount));
        }

        req.recordDelivery(amount, currentDay);
        if (req.getState() == RequestState.DELIVERED) {
            req.setNote("Entregue (" + resolverType + ")");
        }
    }

    private static void creditBuildOrderIfApplicable(ColonySite site, ColonyRequest req, int amount) {
        if (req.getRequesterType() != ColonyRequest.RequesterType.BUILD_ORDER) {
            return;
        }
        for (BuildOrder order : site.getBuildOrderQueue().getOrders()) {
            if (Objects.equals(order.getId(), req.getRequesterId())) {
                order.recordDeliveredMaterial(req.getItemId(), amount);
                break;
            }
        }
    }

    public static boolean cancelRequest(ColonySite site, String requestId, long currentDay, String reason) {
        if (site == null || requestId == null) {
            return false;
        }
        Optional<ColonyRequest> opt = site.findRequest(requestId);
        if (opt.isEmpty() || !opt.get().isOpen()) {
            return false;
        }
        ColonyRequest req = opt.get();
        req.setState(RequestState.CANCELLED);
        req.setAssignedCourierId(null);
        req.setUpdatedDay(currentDay);
        if (reason != null && !reason.isBlank()) {
            req.setNote(reason);
        }
        return true;
    }

    public static int cancelRequestsForOrder(ColonySite site, String orderId, long currentDay) {
        if (site == null || orderId == null) {
            return 0;
        }
        int count = 0;
        for (ColonyRequest req : site.getRequests()) {
            if (req.isOpen()
                    && req.getRequesterType() == ColonyRequest.RequesterType.BUILD_ORDER
                    && orderId.equals(req.getRequesterId())) {
                req.setState(RequestState.CANCELLED);
                req.setAssignedCourierId(null);
                req.setUpdatedDay(currentDay);
                req.setNote("Ordem de obra finalizada ou cancelada");
                count++;
            }
        }
        return count;
    }

    public static void markFailed(ColonyRequest req, long currentDay, String reason) {
        if (req == null) {
            return;
        }
        req.setState(RequestState.FAILED);
        req.setAssignedCourierId(null);
        req.setUpdatedDay(currentDay);
        req.setNote(reason != null ? reason : "Falha na entrega");
    }

    public static List<ColonyRequest> getOpenRequests(ColonySite site) {
        if (site == null) {
            return List.of();
        }
        List<ColonyRequest> out = new ArrayList<>();
        for (ColonyRequest req : site.getRequests()) {
            if (req.isOpen()) {
                out.add(req);
            }
        }
        out.sort(Comparator.comparingInt(ColonyRequest::getPriority).reversed()
                .thenComparingLong(ColonyRequest::getCreatedDay)
                .thenComparing(ColonyRequest::getId));
        return out;
    }

    public static List<ColonyRequest> getPlayerOpenRequests(ColonySite site) {
        List<ColonyRequest> out = new ArrayList<>();
        for (ColonyRequest req : getOpenRequests(site)) {
            if (req.getResolverType() == ResolverType.PLAYER) {
                out.add(req);
            }
        }
        return out;
    }

    public static List<ColonyRequest> getWarehouseDeliveryQueue(ColonySite site) {
        List<ColonyRequest> out = new ArrayList<>();
        for (ColonyRequest req : getOpenRequests(site)) {
            if (req.getResolverType() == ResolverType.WAREHOUSE
                    && req.getState() == RequestState.ASSIGNED
                    && req.getAssignedCourierId() == null) {
                out.add(req);
            }
        }
        return out;
    }
}
