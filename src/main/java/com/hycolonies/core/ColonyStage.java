package com.hycolonies.core;

/**
 * Lifecycle stage for ruins, native villages, and active colonies.
 */
public enum ColonyStage {
    DORMANT_RUIN(false),
    SELECTED_FOR_REVIVAL(true),
    PIONEERS_ARRIVED(true),
    REBUILDING_HALL(true),
    BUILDING_WORKSHOPS(true),
    ESTABLISHING_WAREHOUSE(true),
    THRIVING_COLONY(false),
    FAILED_RUIN(false);

    private final boolean reviving;

    ColonyStage(boolean reviving) {
        this.reviving = reviving;
    }

    public boolean isReviving() {
        return reviving;
    }

    public boolean isActiveSettlement() {
        return this == THRIVING_COLONY || this == ESTABLISHING_WAREHOUSE || this == BUILDING_WORKSHOPS;
    }

    public ColonyStage nextRevivalStage() {
        return switch (this) {
            case SELECTED_FOR_REVIVAL -> PIONEERS_ARRIVED;
            case PIONEERS_ARRIVED -> REBUILDING_HALL;
            case REBUILDING_HALL -> BUILDING_WORKSHOPS;
            case BUILDING_WORKSHOPS -> ESTABLISHING_WAREHOUSE;
            case ESTABLISHING_WAREHOUSE -> THRIVING_COLONY;
            default -> this;
        };
    }
}
