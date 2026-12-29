package com.hycolonies.hytale.preview;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.hytale.BirdEyePlacementController;
import com.hycolonies.hytale.CityCaneTier;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks players holding a City Cane near a colony and toggles planning-mode full previews
 * (all nearby buildings rendered at their final Level 4 structure). Clears immediately when
 * the City Cane is unequipped or the player leaves the colony area.
 */
public final class CityCanePlanningTracker {

    public static final double PLANNING_RANGE = 64.0;
    public static final double MOVE_REFRESH_DISTANCE = 8.0;

    private record PlanningState(String siteId, double lastX, double lastZ, int buildingSignature) {}

    private final BuildingPreviewRenderer renderer;
    private final Map<UUID, PlanningState> activeByPlayer = new ConcurrentHashMap<>();

    public CityCanePlanningTracker(BuildingPreviewRenderer renderer) {
        this.renderer = renderer;
    }

    public BuildingPreviewRenderer getRenderer() {
        return renderer;
    }

    /**
     * Reads the player's active held item ID and returns its {@link CityCaneTier} if it is a City Cane.
     */
    public static Optional<CityCaneTier> readHeldCityCane(Ref<EntityStore> ref, Store<EntityStore> store) {
        if (ref == null || !ref.isValid() || store == null) {
            return Optional.empty();
        }
        try {
            InventoryComponent.Hotbar hotbar = store.getComponent(ref, InventoryComponent.Hotbar.getComponentType());
            if (hotbar != null) {
                ItemStack active = hotbar.getActiveItem();
                if (active != null && !active.isEmpty()) {
                    return CityCaneTier.fromItemId(active.getItemId());
                }
            }
        } catch (RuntimeException ignored) {
            // Safe fallback if inventory component is unavailable
        }
        return Optional.empty();
    }

    /**
     * Polls a single player on the world thread; enables planning previews only while holding a
     * City Cane near a colony (and not inside an active bird's-eye placement session).
     */
    public void pollPlayer(
            PlayerRef playerRef,
            Ref<EntityStore> ref,
            Store<EntityStore> store,
            double px,
            double pz,
            ColonyWorldRegistry registry,
            BirdEyePlacementController birdEyePlacement
    ) {
        if (playerRef == null || renderer == null || registry == null) {
            return;
        }
        UUID uuid = playerRef.getUuid();
        // Do not overwrite an active bird's-eye placement wireframe/preview
        if (birdEyePlacement != null && birdEyePlacement.getSessions().isPlacing(uuid)) {
            activeByPlayer.remove(uuid);
            return;
        }

        Optional<CityCaneTier> heldCane = readHeldCityCane(ref, store);
        if (heldCane.isEmpty()) {
            if (activeByPlayer.remove(uuid) != null) {
                renderer.clear(playerRef);
            }
            return;
        }

        ColonySite nearest = findNearestColonyWithBuildings(registry, px, pz);
        if (nearest == null) {
            if (activeByPlayer.remove(uuid) != null) {
                renderer.clear(playerRef);
            }
            return;
        }

        // Town Hall permissions: planning previews only for ranks allowed to use the City Cane.
        if (!com.hycolonies.core.permission.PermissionService.allows(nearest, uuid,
                com.hycolonies.core.permission.ColonyAction.USE_CITY_CANE)) {
            if (activeByPlayer.remove(uuid) != null) {
                renderer.clear(playerRef);
            }
            return;
        }

        List<ColonyBuilding> nearby = new ArrayList<>();
        for (ColonyBuilding b : nearest.getBuildings()) {
            if (b == null) continue;
            double dx = b.getAnchorX() - px;
            double dz = b.getAnchorZ() - pz;
            if (dx * dx + dz * dz <= PLANNING_RANGE * PLANNING_RANGE) {
                nearby.add(b);
            }
        }
        nearby.sort(Comparator.comparingDouble(b -> {
            double dx = b.getAnchorX() - px;
            double dz = b.getAnchorZ() - pz;
            return dx * dx + dz * dz;
        }));

        int sig = nearby.size() * 31 + nearby.stream().mapToInt(ColonyBuilding::getLevel).sum();
        PlanningState prev = activeByPlayer.get(uuid);
        if (prev != null && prev.siteId().equals(nearest.getId()) && prev.buildingSignature() == sig) {
            double moved = Math.hypot(px - prev.lastX(), pz - prev.lastZ());
            if (moved < MOVE_REFRESH_DISTANCE) {
                return;
            }
        }

        renderer.renderPlanningMode(playerRef, nearest, nearby);
        activeByPlayer.put(uuid, new PlanningState(nearest.getId(), px, pz, sig));
    }

    public void onPlayerDisconnect(UUID playerId) {
        if (playerId != null) {
            activeByPlayer.remove(playerId);
        }
    }

    private static ColonySite findNearestColonyWithBuildings(ColonyWorldRegistry registry, double px, double pz) {
        ColonySite best = null;
        double bestDist = PLANNING_RANGE;
        for (ColonySite site : registry.getSites()) {
            if (site == null || site.getBuildings().isEmpty()) {
                continue;
            }
            double dist = site.distanceTo(px, pz);
            if (dist <= bestDist) {
                bestDist = dist;
                best = site;
            }
        }
        return best;
    }
}
