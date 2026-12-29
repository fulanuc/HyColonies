package com.hycolonies.core.request;

/**
 * Lifecycle state of an asynchronous {@link ColonyRequest}.
 */
public enum RequestState {
    CREATED,
    ASSIGNED,
    IN_PROGRESS,
    DELIVERED,
    CANCELLED,
    FAILED;

    public boolean isOpen() {
        return this == CREATED || this == ASSIGNED || this == IN_PROGRESS;
    }

    public boolean isTerminal() {
        return !isOpen();
    }
}
