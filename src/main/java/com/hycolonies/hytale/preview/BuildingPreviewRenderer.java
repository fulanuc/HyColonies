package com.hycolonies.hytale.preview;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.ColonyBuilding;
import com.hypixel.hytale.server.core.universe.PlayerRef;

import java.util.List;

/**
 * Abstraction for per-player in-world full-structure building previews (holograms).
 * Isolated behind an interface so the rendering transport can evolve cleanly across Hytale versions.
 */
public interface BuildingPreviewRenderer {

    /**
     * Renders the full final-level (level 4) preview of the building currently being placed,
     * plus the full final-level previews of nearby already-founded buildings so the player
     * can see the entire planned city layout.
     */
    void renderPlacementPreview(
            PlayerRef playerRef,
            ColonySite site,
            BuildingBlueprint placingBlueprint,
            int anchorX,
            int anchorY,
            int anchorZ,
            int rotationSteps,
            boolean mirrored,
            boolean valid,
            List<ColonyBuilding> nearbyBuildings
    );

    /**
     * Planning mode (while holding a City Cane): renders the full final-level (level 4)
     * structure of every nearby building in the colony.
     */
    void renderPlanningMode(
            PlayerRef playerRef,
            ColonySite site,
            List<ColonyBuilding> nearbyBuildings
    );

    /**
     * Briefly flashes a single building's full final-level preview (e.g. for 5 seconds)
     * when a player attempts to place a non-whitelisted block inside its reserved area.
     */
    void flashReservedAreaPreview(
            PlayerRef playerRef,
            ColonyBuilding building,
            float durationSeconds
    );

    /** Clears all active preview shapes for this player (used when exiting build/planning mode). */
    void clear(PlayerRef playerRef);
}
