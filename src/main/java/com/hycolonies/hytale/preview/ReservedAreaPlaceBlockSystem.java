package com.hycolonies.hytale.preview;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.building.BuildingManager;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.SoftDecorWhitelist;
import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.event.events.ecs.PlaceBlockEvent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3i;

import java.util.Optional;

/**
 * ECS block-placement listener: when a player attempts to place a non-whitelisted block inside
 * a building's reserved max-level footprint, briefly flashes that building's full final-level
 * hologram preview (5 seconds) and warns the player which building will grow there.
 */
public final class ReservedAreaPlaceBlockSystem extends EntityEventSystem<EntityStore, PlaceBlockEvent> {

    private final ColonyWorldRegistry registry;
    private final BuildingPreviewRenderer previewRenderer;

    public ReservedAreaPlaceBlockSystem(
            ColonyWorldRegistry registry,
            BuildingPreviewRenderer previewRenderer
    ) {
        super(PlaceBlockEvent.class);
        this.registry = registry;
        this.previewRenderer = previewRenderer;
    }

    @Override
    public Query<EntityStore> getQuery() {
        return Query.any();
    }

    @Override
    public void handle(
            int index,
            ArchetypeChunk<EntityStore> chunk,
            Store<EntityStore> store,
            CommandBuffer<EntityStore> commandBuffer,
            PlaceBlockEvent event
    ) {
        if (event == null || event.isCancelled() || registry == null || previewRenderer == null) {
            return;
        }
        Vector3i pos = event.getTargetBlock();
        if (pos == null) {
            return;
        }
        ItemStack item = event.getItemInHand();
        String itemId = item != null ? item.getItemId() : null;
        // Soft decor (garden plots, fences, paths, lamps, benches) is explicitly allowed in reserved areas
        if (SoftDecorWhitelist.isAllowedInReservedArea(itemId)) {
            return;
        }

        for (ColonySite site : registry.getSites()) {
            Optional<ColonyBuilding> opt = BuildingManager.findBuildingReserving(site, pos.x, pos.z);
            if (opt.isPresent()) {
                ColonyBuilding building = opt.get();
                PlayerRef playerRef = chunk.getComponent(index, PlayerRef.getComponentType());
                if (playerRef != null) {
                    previewRenderer.flashReservedAreaPreview(
                            playerRef,
                            building,
                            DisplayDebugBuildingPreviewRenderer.DEFAULT_FLASH_SECONDS
                    );
                    playerRef.sendMessage(Message.raw(
                            "[HyColonies] Área reservada para " + building.getType().getDisplayName()
                                    + " (" + building.getId() + ", tamanho final "
                                    + building.getFootprintWidth() + "x" + building.getFootprintDepth()
                                    + "). Qualquer bloco ou movel colocado aqui será removido pelo Construtor durante a evolucao e guardado nos baus do Armazém (nada se perde)."
                    ));
                }
                return;
            }
        }
    }
}
