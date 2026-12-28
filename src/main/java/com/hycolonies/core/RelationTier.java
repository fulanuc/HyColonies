package com.hycolonies.core;

/**
 * Diplomatic tier derived from pairwise reputation (-100 to +100).
 */
public enum RelationTier {
    HOSTILE,
    RIVAL,
    NEUTRAL,
    FRIENDLY,
    ALLIED;

    public static RelationTier fromReputation(int reputation) {
        if (reputation <= -50) {
            return HOSTILE;
        }
        if (reputation <= -15) {
            return RIVAL;
        }
        if (reputation < 25) {
            return NEUTRAL;
        }
        if (reputation < 65) {
            return FRIENDLY;
        }
        return ALLIED;
    }
}
