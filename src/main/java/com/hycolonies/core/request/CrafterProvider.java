package com.hycolonies.core.request;

import com.hycolonies.core.ColonySite;

/**
 * Pluggable crafter resolver interface (stubbed in Phase 1; implemented by industrial crafters in Phase 3).
 */
public interface CrafterProvider {

    CrafterProvider NO_OP = new CrafterProvider() {
        @Override
        public boolean canCraft(ColonySite site, String itemId) {
            return false;
        }

        @Override
        public String assignCraftOrder(ColonySite site, ColonyRequest request, long currentDay) {
            return null;
        }
    };

    /**
     * Returns true if any active crafter building in {@code site} knows a recipe for {@code itemId}.
     */
    boolean canCraft(ColonySite site, String itemId);

    /**
     * Assigns {@code request} to a crafter and returns the crafter's building/worker ID, or {@code null} if unable.
     */
    String assignCraftOrder(ColonySite site, ColonyRequest request, long currentDay);
}
