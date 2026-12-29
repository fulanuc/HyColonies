package com.hycolonies.core.building;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Priority queue of {@link BuildOrder}s owned by a {@link com.hycolonies.core.ColonySite}.
 */
public class BuildOrderQueue {

    private List<BuildOrder> orders = new ArrayList<>();

    public BuildOrderQueue() {
    }

    public void ensureInitialized() {
        if (orders == null) {
            orders = new ArrayList<>();
        }
        for (BuildOrder o : orders) {
            if (o != null) {
                o.ensureInitialized();
            }
        }
    }

    public void enqueue(BuildOrder order) {
        ensureInitialized();
        if (order != null) {
            orders.add(order);
            orders.sort(Comparator.comparingInt(BuildOrder::getPriority).reversed()
                    .thenComparingLong(BuildOrder::getCreatedDay));
        }
    }

    public List<BuildOrder> getOrders() {
        ensureInitialized();
        return Collections.unmodifiableList(orders);
    }

    public List<BuildOrder> getActiveOrders() {
        ensureInitialized();
        List<BuildOrder> active = new ArrayList<>();
        for (BuildOrder o : orders) {
            if (o != null && !o.isCompleted()) {
                active.add(o);
            }
        }
        return active;
    }

    public Optional<BuildOrder> getActiveOrderForBuilding(String buildingId) {
        ensureInitialized();
        if (buildingId == null) {
            return Optional.empty();
        }
        for (BuildOrder o : orders) {
            if (o != null && !o.isCompleted() && buildingId.equals(o.getBuildingId())) {
                return Optional.of(o);
            }
        }
        return Optional.empty();
    }

    public Optional<BuildOrder> nextPendingOrder() {
        ensureInitialized();
        for (BuildOrder o : orders) {
            if (o != null && !o.isCompleted()) {
                return Optional.of(o);
            }
        }
        return Optional.empty();
    }

    public boolean cancelOrder(String orderId) {
        ensureInitialized();
        return orders.removeIf(o -> o != null && o.getId().equals(orderId) && !o.isCompleted());
    }
}
