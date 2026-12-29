package com.hycolonies.core.request;

import java.util.Objects;

/**
 * Persisted asynchronous logistics request in a colony's request graph.
 * Supports parent/child sub-requests, ordered resolver assignment, and partial or full delivery.
 */
public class ColonyRequest {

    public enum RequesterType {
        COLONIST,
        BUILDING,
        BUILD_ORDER
    }

    private String id;
    private String colonyId;
    private RequesterType requesterType;
    private String requesterId;
    private String requesterBuildingId;
    private String requesterColonistId;
    private RequestCategory category;
    private String itemId;
    private String displayLabel;
    private int quantityRequested;
    private int quantityDelivered;
    private RequestState state;
    private ResolverType resolverType;
    private String resolverId;
    private String assignedCourierId;
    private String parentRequestId;
    private int priority;
    private long createdDay;
    private long updatedDay;
    private String note;

    public ColonyRequest() {
        this.state = RequestState.CREATED;
        this.resolverType = ResolverType.NONE;
        this.category = RequestCategory.ITEM;
        this.requesterType = RequesterType.COLONIST;
    }

    public ColonyRequest(
            String id,
            String colonyId,
            RequesterType requesterType,
            String requesterId,
            String requesterBuildingId,
            String requesterColonistId,
            RequestCategory category,
            String itemId,
            int quantityRequested,
            int priority,
            long createdDay
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.colonyId = Objects.requireNonNull(colonyId, "colonyId");
        this.requesterType = requesterType != null ? requesterType : RequesterType.COLONIST;
        this.requesterId = Objects.requireNonNull(requesterId, "requesterId");
        this.requesterBuildingId = requesterBuildingId;
        this.requesterColonistId = requesterColonistId;
        this.category = category != null ? category : RequestCategory.ITEM;
        this.itemId = Objects.requireNonNull(itemId, "itemId");
        this.displayLabel = itemId;
        this.quantityRequested = Math.max(1, quantityRequested);
        this.quantityDelivered = 0;
        this.state = RequestState.CREATED;
        this.resolverType = ResolverType.NONE;
        this.priority = priority;
        this.createdDay = Math.max(0L, createdDay);
        this.updatedDay = this.createdDay;
    }

    public void ensureInitialized() {
        if (state == null) {
            state = RequestState.CREATED;
        }
        if (resolverType == null) {
            resolverType = ResolverType.NONE;
        }
        if (category == null) {
            category = RequestCategory.ITEM;
        }
        if (requesterType == null) {
            requesterType = RequesterType.COLONIST;
        }
        if (quantityRequested < 1) {
            quantityRequested = 1;
        }
        if (quantityDelivered < 0) {
            quantityDelivered = 0;
        }
        if (displayLabel == null || displayLabel.isBlank()) {
            displayLabel = itemId != null ? itemId : "";
        }
    }

    public int getRemainingQuantity() {
        ensureInitialized();
        return Math.max(0, quantityRequested - quantityDelivered);
    }

    public boolean isOpen() {
        ensureInitialized();
        return state.isOpen();
    }

    public boolean isTerminal() {
        ensureInitialized();
        return state.isTerminal();
    }

    public void recordDelivery(int amount, long day) {
        ensureInitialized();
        if (amount <= 0) {
            return;
        }
        this.quantityDelivered = Math.min(quantityRequested, quantityDelivered + amount);
        this.updatedDay = Math.max(this.updatedDay, day);
        if (this.quantityDelivered >= this.quantityRequested) {
            this.state = RequestState.DELIVERED;
            this.assignedCourierId = null;
        }
    }

    public String getId() { return id; }
    public String getColonyId() { return colonyId; }
    public RequesterType getRequesterType() { return requesterType; }
    public String getRequesterId() { return requesterId; }
    public String getRequesterBuildingId() { return requesterBuildingId; }
    public void setRequesterBuildingId(String requesterBuildingId) { this.requesterBuildingId = requesterBuildingId; }
    public String getRequesterColonistId() { return requesterColonistId; }
    public void setRequesterColonistId(String requesterColonistId) { this.requesterColonistId = requesterColonistId; }
    public RequestCategory getCategory() { return category; }
    public String getItemId() { return itemId; }
    public String getDisplayLabel() { ensureInitialized(); return displayLabel; }
    public void setDisplayLabel(String displayLabel) { this.displayLabel = displayLabel; }
    public int getQuantityRequested() { return quantityRequested; }
    public int getQuantityDelivered() { return quantityDelivered; }
    public RequestState getState() { ensureInitialized(); return state; }
    public void setState(RequestState state) { this.state = state != null ? state : RequestState.CREATED; }
    public ResolverType getResolverType() { ensureInitialized(); return resolverType; }
    public void setResolverType(ResolverType resolverType) { this.resolverType = resolverType != null ? resolverType : ResolverType.NONE; }
    public String getResolverId() { return resolverId; }
    public void setResolverId(String resolverId) { this.resolverId = resolverId; }
    public String getAssignedCourierId() { return assignedCourierId; }
    public void setAssignedCourierId(String assignedCourierId) { this.assignedCourierId = assignedCourierId; }
    public String getParentRequestId() { return parentRequestId; }
    public void setParentRequestId(String parentRequestId) { this.parentRequestId = parentRequestId; }
    public int getPriority() { return priority; }
    public void setPriority(int priority) { this.priority = priority; }
    public long getCreatedDay() { return createdDay; }
    public long getUpdatedDay() { return updatedDay; }
    public void setUpdatedDay(long updatedDay) { this.updatedDay = updatedDay; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
