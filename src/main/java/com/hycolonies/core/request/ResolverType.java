package com.hycolonies.core.request;

/**
 * Ordered resolver tier that fulfills a {@link ColonyRequest}.
 */
public enum ResolverType {
    NONE,
    SELF_INVENTORY,
    WAREHOUSE,
    CRAFTER,
    PLAYER,
    NPC_AUTO
}
