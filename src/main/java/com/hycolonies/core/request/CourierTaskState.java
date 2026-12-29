package com.hycolonies.core.request;

/**
 * Persisted active delivery task state for a Courier colonist.
 */
public class CourierTaskState {

    public enum Phase {
        IDLE,
        WALKING_TO_WAREHOUSE,
        WALKING_TO_REQUESTER
    }

    private String courierColonistId;
    private String requestId;
    private Phase phase = Phase.IDLE;
    private String carryingItemId;
    private int carryingQuantity;

    public CourierTaskState() {
    }

    public CourierTaskState(String courierColonistId) {
        this.courierColonistId = courierColonistId;
        this.phase = Phase.IDLE;
    }

    public String getCourierColonistId() { return courierColonistId; }
    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
    public Phase getPhase() { return phase != null ? phase : Phase.IDLE; }
    public void setPhase(Phase phase) { this.phase = phase != null ? phase : Phase.IDLE; }
    public String getCarryingItemId() { return carryingItemId; }
    public void setCarryingItemId(String carryingItemId) { this.carryingItemId = carryingItemId; }
    public int getCarryingQuantity() { return carryingQuantity; }
    public void setCarryingQuantity(int carryingQuantity) { this.carryingQuantity = Math.max(0, carryingQuantity); }

    public boolean isBusy() {
        return getPhase() != Phase.IDLE && requestId != null && !requestId.isBlank();
    }

    public void reset() {
        this.requestId = null;
        this.phase = Phase.IDLE;
        this.carryingItemId = null;
        this.carryingQuantity = 0;
    }
}
