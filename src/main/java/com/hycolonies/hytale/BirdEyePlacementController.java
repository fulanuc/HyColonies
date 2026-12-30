package com.hycolonies.hytale;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.packets.interface_.Page;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.event.events.player.PlayerDisconnectEvent;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Coordinates grid-anchor bird's-eye colony placement:
 * City Cane held-item gating, combat tag & activation cooldown anti-exploit guards,
 * underground-friendly ceiling-clamped overhead camera, live green/red ground wireframe preview,
 * compact placement UI controls, and clean teardown on confirm, cancel, damage, item swap, dismiss, disconnect, or shutdown.
 */
public final class BirdEyePlacementController {

    /** Pure validation result for entering bird's-eye placement based on server config and held main-hand item. */
    public record PlacementAccess(
            boolean allowed,
            CityCaneTier tier,
            int maxRadius,
            int maxCameraHeight,
            String denialMessage
    ) {
    }

    private final HyColoniesPlugin plugin;
    private final BirdEyeSessionRegistry sessions;
    private final CombatGuardTracker combatGuard;

    public BirdEyePlacementController(HyColoniesPlugin plugin) {
        this.plugin = plugin;
        this.sessions = new BirdEyeSessionRegistry();
        this.combatGuard = new CombatGuardTracker();
    }

    public BirdEyeSessionRegistry getSessions() {
        return sessions;
    }

    public CombatGuardTracker getCombatGuard() {
        return combatGuard;
    }

    /**
     * Pure held-item gating rule: verifies whether bird's-eye placement is enabled and whether
     * the player is holding a valid City Cane when {@code requireCityCane} is active.
     */
    public static PlacementAccess resolvePlacementAccess(
            boolean allowBirdEyePlacement,
            boolean requireCityCane,
            String heldItemId
    ) {
        if (!allowBirdEyePlacement) {
            return new PlacementAccess(
                    false,
                    null,
                    0,
                    0,
                    "A visão aérea está desativada neste servidor (allowBirdEyePlacement=false)."
            );
        }
        Optional<CityCaneTier> heldTier = CityCaneTier.fromItemId(heldItemId);
        if (requireCityCane) {
            if (heldTier.isEmpty()) {
                return new PlacementAccess(
                        false,
                        null,
                        0,
                        0,
                        "Segure uma City Cane na mão principal para usar a visão aérea (crafte na Bancada/Fieldcraft ou use /hycolonies cane [1-4])."
                );
            }
            CityCaneTier tier = heldTier.get();
            return new PlacementAccess(true, tier, tier.getMaxRadius(), tier.getMaxCameraHeight(), null);
        }
        if (heldTier.isPresent()) {
            CityCaneTier tier = heldTier.get();
            return new PlacementAccess(true, tier, tier.getMaxRadius(), tier.getMaxCameraHeight(), null);
        }
        return new PlacementAccess(
                true,
                null,
                (int) PlacementGroundRules.MAX_PLACEMENT_DISTANCE,
                (int) BirdEyeCameraRig.OVERHEAD_DISTANCE,
                null
        );
    }

    /**
     * Enters bird's-eye placement for the player after checking server flags, City Cane in hand,
     * combat tag, and activation cooldown.
     */
    public void begin(
            PlayerRef playerRef,
            Ref<EntityStore> ref,
            Store<EntityStore> store,
            World world,
            String colonyName,
            String specializationRaw
    ) {
        if (playerRef == null || ref == null || store == null || world == null) {
            return;
        }
        String cleanName = colonyName != null ? colonyName.trim() : "";
        if (cleanName.isBlank()) {
            playerRef.sendMessage(Message.raw("[HyColonies] Informe um nome para a colônia."));
            return;
        }

        HyColoniesConfig cfg = plugin.getConfig();
        String heldItemId = readHeldItemId(store, ref);
        PlacementAccess access = resolvePlacementAccess(cfg.allowBirdEyePlacement, cfg.requireCityCane, heldItemId);
        if (!access.allowed()) {
            playerRef.sendMessage(Message.raw("[HyColonies] " + access.denialMessage()));
            return;
        }

        long combatRemaining = combatGuard.remainingCombatCooldownSeconds(
                playerRef.getUuid(),
                cfg.birdEyeCombatCooldownSeconds
        );
        if (combatRemaining > 0L) {
            playerRef.sendMessage(Message.raw(
                    "[HyColonies] Você está em combate! Aguarde " + combatRemaining
                            + "s para usar a visão aérea."
            ));
            return;
        }

        long activationRemaining = combatGuard.remainingActivationCooldownSeconds(
                playerRef.getUuid(),
                cfg.birdEyeActivationCooldownSeconds
        );
        if (activationRemaining > 0L) {
            playerRef.sendMessage(Message.raw(
                    "[HyColonies] Aguarde " + activationRemaining
                            + "s de cooldown antes de abrir a visão aérea novamente."
            ));
            return;
        }

        ColonySpecialization spec = parseSpecialization(specializationRaw);
        double[] playerPos = readPlayerPosition(ref, store);
        {
            // Town Hall permissions: founding/placing with the City Cane inside another player colony's área.
            int bx = (int) Math.floor(playerPos[0]);
            int bz = (int) Math.floor(playerPos[2]);
            for (com.hycolonies.core.ColonySite other : plugin.getCoordinator().getRegistry().getSites()) {
                if (com.hycolonies.core.permission.PermissionService.isEnforced(other)
                        && com.hycolonies.core.permission.PermissionService.isInsideColonyArea(other, bx, bz)) {
                    com.hycolonies.core.permission.PermissionService.Decision d =
                            com.hycolonies.core.permission.PermissionService.check(other,
                                    com.hycolonies.core.permission.PermissionService.Actor.player(playerRef.getUuid(), playerRef.getUsername()),
                                    com.hycolonies.core.permission.ColonyAction.USE_CITY_CANE);
                    if (!d.allowed()) {
                        playerRef.sendMessage(Message.raw("[HyColonies] " + d.reason()));
                        return;
                    }
                }
            }
        }
        int startX = (int) Math.floor(playerPos[0]);
        int fallbackY = (int) Math.floor(playerPos[1]);
        int startZ = (int) Math.floor(playerPos[2]);
        int anchorY = resolveAnchorFloorY(world, startX, startZ, fallbackY);

        BirdEyePlacementSession session = new BirdEyePlacementSession(
                playerRef.getUuid(),
                cleanName,
                spec,
                startX,
                anchorY,
                startZ,
                access.tier(),
                access.maxRadius(),
                access.maxCameraHeight()
        );
        combatGuard.recordActivation(playerRef.getUuid());
        sessions.begin(session);
        protectBody(ref, store, true);

        revalidateSession(session, playerPos[0], playerPos[2]);
        float camHeight = BirdEyeCameraRig.resolveCameraHeight(
                world,
                session.getAnchorX(),
                session.getAnchorY(),
                session.getAnchorZ(),
                session.getMaxCameraHeight(),
                cfg.birdEyeCeilingClearance
        );
        session.setCurrentCameraHeight(camHeight);

        BirdEyeCameraRig.focusOnAnchor(
                playerRef,
                playerPos[0], playerPos[1], playerPos[2],
                session.getAnchorX(), session.getAnchorY(), session.getAnchorZ(),
                camHeight + session.getCameraLift()
        );
        BirdEyeWireframePreview.send(playerRef, session);

        Player player = store.getComponent(ref, Player.getComponentType());
        if (player != null) {
            player.getPageManager().openCustomPage(ref, store, new BirdEyePlacementPage(playerRef, plugin, world));
        }

        String caneLabel = access.tier() != null
                ? " [" + access.tier().getDisplayName() + ", raio " + session.getMaxRadius() + "m]"
                : "";
        playerRef.sendMessage(Message.raw(
                "[HyColonies] Visão aérea ativada para '" + cleanName + "' (" + spec.name()
                        + ")" + caneLabel + ". Use o painel para mover a âncora, girar e confirmar."
        ));
    }

    /**
     * Bird's-eye placement of one colony building chosen in the building list.
     * Reuses the founding camera, movement, rotation and confirmation.
     */
    public void beginBuilding(
            PlayerRef playerRef,
            Ref<EntityStore> ref,
            Store<EntityStore> store,
            World world,
            String colonyId,
            com.hycolonies.core.building.BuildingType type,
            String variantId,
            int rotationSteps,
            boolean mirrored
    ) {
        if (playerRef == null || ref == null || store == null || world == null || type == null) {
            return;
        }
        HyColoniesConfig cfg = plugin.getConfig();
        String heldItemId = readHeldItemId(store, ref);
        PlacementAccess access = resolvePlacementAccess(cfg.allowBirdEyePlacement, true, heldItemId);
        if (!access.allowed()) {
            playerRef.sendMessage(Message.raw("[HyColonies] Segure o City Cane para abrir o menu."));
            return;
        }
        double[] playerPos = readPlayerPosition(ref, store);
        int startX = (int) Math.floor(playerPos[0]);
        int fallbackY = (int) Math.floor(playerPos[1]);
        int startZ = (int) Math.floor(playerPos[2]);
        int anchorY = resolveAnchorFloorY(world, startX, startZ, fallbackY);
        String label = type.getDisplayName();
        BirdEyePlacementSession session = new BirdEyePlacementSession(
                playerRef.getUuid(),
                label,
                null,
                startX,
                anchorY,
                startZ,
                access.tier(),
                access.maxRadius(),
                access.maxCameraHeight()
        );
        session.setBuildingPlacement(colonyId, type.name(), variantId, mirrored);
        for (int i = 0; i < Math.floorMod(rotationSteps, 4); i++) {
            session.rotateClockwise();
        }
        sessions.begin(session);
        protectBody(ref, store, true);
        revalidateSession(session, playerPos[0], playerPos[2]);
        float camHeight = BirdEyeCameraRig.resolveCameraHeight(
                world,
                session.getAnchorX(),
                session.getAnchorY(),
                session.getAnchorZ(),
                session.getMaxCameraHeight(),
                cfg.birdEyeCeilingClearance
        );
        session.setCurrentCameraHeight(camHeight);
        BirdEyeCameraRig.focusOnAnchor(
                playerRef,
                playerPos[0], playerPos[1], playerPos[2],
                session.getAnchorX(), session.getAnchorY(), session.getAnchorZ(),
                camHeight + session.getCameraLift()
        );
        BirdEyeWireframePreview.send(playerRef, session);
        Player player = store.getComponent(ref, Player.getComponentType());
        if (player != null) {
            player.getPageManager().openCustomPage(ref, store, new BirdEyePlacementPage(playerRef, plugin, world));
        }
        playerRef.sendMessage(Message.raw(
                "[HyColonies] Visão aérea ativada para posicionar " + label + ". Use o painel para mover, girar e confirmar."
        ));
    }

    /**
     * Moves the session anchor N/S/E/W, resolves floor Y (underground-safe), revalidates,
     * clamps camera height under any cavern ceiling, and updates camera + wireframe.
     *
     * @return {@code true} if the session remains active; {@code false} if canceled (e.g. City Cane unequipped).
     */
    public boolean move(
            PlayerRef playerRef,
            Ref<EntityStore> ref,
            Store<EntityStore> store,
            World world,
            BirdEyePlacementSession.Direction direction
    ) {
        if (playerRef == null || direction == null) {
            return false;
        }
        if (!verifyStillHoldingCane(playerRef, ref, store)) {
            return false;
        }
        Optional<BirdEyePlacementSession> opt = sessions.get(playerRef.getUuid());
        if (opt.isEmpty()) {
            return false;
        }
        BirdEyePlacementSession session = opt.get();
        session.move(direction);

        int resolvedY = resolveAnchorFloorY(
                world,
                session.getAnchorX(),
                session.getAnchorZ(),
                session.getAnchorY()
        );
        session.setAnchorY(resolvedY);

        double[] playerPos = readPlayerPosition(ref, store);
        revalidateSession(session, playerPos[0], playerPos[2]);

        float camHeight = BirdEyeCameraRig.resolveCameraHeight(
                world,
                session.getAnchorX(),
                session.getAnchorY(),
                session.getAnchorZ(),
                session.getMaxCameraHeight(),
                plugin.getConfig().birdEyeCeilingClearance
        );
        session.setCurrentCameraHeight(camHeight);

        BirdEyeCameraRig.focusOnAnchor(
                playerRef,
                playerPos[0], playerPos[1], playerPos[2],
                session.getAnchorX(), session.getAnchorY(), session.getAnchorZ(),
                camHeight + session.getCameraLift()
        );
        BirdEyeWireframePreview.send(playerRef, session);
        return true;
    }


    public boolean liftCamera(PlayerRef playerRef, Ref<EntityStore> ref, Store<EntityStore> store, World world, int delta) {
        if (playerRef == null) {
            return false;
        }
        if (!verifyStillHoldingCane(playerRef, ref, store)) {
            return false;
        }
        Optional<BirdEyePlacementSession> opt = sessions.get(playerRef.getUuid());
        if (opt.isEmpty()) {
            return false;
        }
        BirdEyePlacementSession session = opt.get();
        session.addCameraLift(delta);
        clampCameraLift(world, session);
        double[] playerPos = readPlayerPosition(ref, store);
        float camHeight = BirdEyeCameraRig.resolveCameraHeight(
                world,
                session.getAnchorX(),
                session.getAnchorY(),
                session.getAnchorZ(),
                session.getMaxCameraHeight(),
                plugin.getConfig().birdEyeCeilingClearance
        );
        BirdEyeCameraRig.focusOnAnchor(
                playerRef,
                playerPos[0], playerPos[1], playerPos[2],
                session.getAnchorX(), session.getAnchorY(), session.getAnchorZ(),
                camHeight + session.getCameraLift()
        );
        return true;
    }


    /** Camera stays at least 6 blocks above the terrain and buildings under the anchor and preview. */
    private void clampCameraLift(World world, BirdEyePlacementSession session) {
        float base = BirdEyeCameraRig.resolveCameraHeight(
                world, session.getAnchorX(), session.getAnchorY(), session.getAnchorZ(),
                session.getMaxCameraHeight(), plugin.getConfig().birdEyeCeilingClearance);
        int top = session.getAnchorY();
        if (world != null) {
            for (int dx = -8; dx <= 8; dx += 4) {
                for (int dz = -8; dz <= 8; dz += 4) {
                    Integer surface = SettlementBuilder.resolveSurfaceYIfLoaded(
                            world, session.getAnchorX() + dx, session.getAnchorZ() + dz);
                    if (surface != null) {
                        top = Math.max(top, surface);
                    }
                }
            }
        }
        double minY = top + 6.0;
        double camY = session.getAnchorY() + base + session.getCameraLift();
        if (camY < minY) {
            session.addCameraLift((int) Math.ceil(minY - camY));
        }
    }

    public boolean cycleDiagram(PlayerRef playerRef, boolean variant) {
        Optional<BirdEyePlacementSession> opt = sessions.get(playerRef.getUuid());
        if (opt.isEmpty() || !opt.get().isBuildingPlacement()) {
            return false;
        }
        BirdEyePlacementSession session = opt.get();
        com.hycolonies.core.building.BuildingType[] all = com.hycolonies.core.building.BuildingType.values();
        if (!variant) {
            int next = (session.getDiagramTypeIdx() + 1) % all.length;
            session.setDiagramTypeIdx(next);
            session.setDiagramVariantIdx(0);
        } else {
            session.setDiagramVariantIdx(session.getDiagramVariantIdx() + 1);
        }
        com.hycolonies.core.building.BuildingType type = all[Math.floorMod(session.getDiagramTypeIdx(), all.length)];
        var variants = com.hycolonies.core.building.BlueprintRegistry.getInstance().getVariants(type);
        String vid = variants.isEmpty() ? null : variants.get(Math.floorMod(session.getDiagramVariantIdx(), variants.size())).getVariantId();
        session.setBuildingPlacement(session.getBuildingColonyId(), type.name(), vid, session.isBuildingMirrored());
        BirdEyeWireframePreview.send(playerRef, session);
        return true;
    }

    /** Toggles anchor movement step between 1 and 5 blocks. Returns {@code false} if canceled due to item swap. */
    public boolean toggleStep(PlayerRef playerRef, Ref<EntityStore> ref, Store<EntityStore> store) {
        if (playerRef == null) {
            return false;
        }
        if (!verifyStillHoldingCane(playerRef, ref, store)) {
            return false;
        }
        sessions.get(playerRef.getUuid()).ifPresent(BirdEyePlacementSession::toggleStepSize);
        return true;
    }

    /** Rotates colony orientation by +90 degrees and refreshes the wireframe orientation marker. */
    public boolean rotate(PlayerRef playerRef, Ref<EntityStore> ref, Store<EntityStore> store) {
        if (playerRef == null) {
            return false;
        }
        if (!verifyStillHoldingCane(playerRef, ref, store)) {
            return false;
        }
        sessions.get(playerRef.getUuid()).ifPresent(session -> {
            session.rotateClockwise();
            BirdEyeWireframePreview.send(playerRef, session);
        });
        return true;
    }

    /**
     * Confirms placement when the current anchor is valid.
     * Clears wireframe, restores normal camera, founds and builds the colony, and sends chat confirmation.
     *
     * @return {@code true} if founded or session ended; {@code false} if invalid (session remains open).
     */
    public boolean confirm(
            PlayerRef playerRef,
            Ref<EntityStore> ref,
            Store<EntityStore> store,
            World world
    ) {
        if (playerRef == null || world == null) {
            return false;
        }
        if (!verifyStillHoldingCane(playerRef, ref, store)) {
            return true;
        }
        Optional<BirdEyePlacementSession> opt = sessions.get(playerRef.getUuid());
        if (opt.isEmpty()) {
            return true;
        }
        BirdEyePlacementSession session = opt.get();

        int resolvedY = resolveAnchorFloorY(
                world,
                session.getAnchorX(),
                session.getAnchorZ(),
                session.getAnchorY()
        );
        session.setAnchorY(resolvedY);
        double[] playerPos = readPlayerPosition(ref, store);
        revalidateSession(session, playerPos[0], playerPos[2]);

        if (!session.isValid()) {
            BirdEyeWireframePreview.send(playerRef, session);
            playerRef.sendMessage(Message.raw("[HyColonies] " + session.getValidationMessage()));
            return false;
        }
        if (session.isBuildingPlacement()) {
            return confirmBuilding(playerRef, ref, store, session);
        }
        var hallBp = com.hycolonies.core.building.BlueprintRegistry.getInstance()
                .getDefault(com.hycolonies.core.building.BuildingType.TOWN_HALL);
        if (hallBp != null && plugin.getSettlementBuilder() != null
                && plugin.getSettlementBuilder().isMostlyDeepWater(world,
                hallBp.footprintBounds(session.getAnchorX(), session.getAnchorY(), session.getAnchorZ(), session.getRotationSteps()),
                session.getAnchorY())) {
            playerRef.sendMessage(Message.raw("[HyColonies] Colocação bloqueada: a maior parte do footprint está em água profunda."));
            return false;
        }

        sessions.cancel(playerRef.getUuid());
        BirdEyeWireframePreview.clear(playerRef);
        protectBody(ref, store, false);
        BirdEyeCameraRig.restoreNormal(playerRef, ref, store);

        ColonySite created;
        synchronized (plugin) {
            ColonyWorldRegistry registry = plugin.getCoordinator().getRegistry();
            String id = registry.generateSlugId(session.getColonyName());
            created = registry.registerPlayerColony(
                    id,
                    session.getColonyName(),
                    session.getAnchorX(),
                    session.getAnchorY(),
                    session.getAnchorZ(),
                    session.getSpecialization()
            );
        }
        com.hycolonies.hytale.permission.GovernanceCommandSupport.recordFounder(created.getName(), playerRef);
        String foundation = plugin.foundColonyByBlueprints(world, created);
        plugin.saveRegistryQuietly();

        playerRef.sendMessage(Message.raw(
                "[HyColonies] Colônia '" + created.getName() + "' fundada em ("
                        + session.getAnchorX() + ", " + session.getAnchorY() + ", " + session.getAnchorZ()
                        + ") [rotação " + session.getRotationDegrees() + " deg]! " + foundation
        ));
        return true;
    }

    private boolean confirmBuilding(PlayerRef playerRef, Ref<EntityStore> ref, Store<EntityStore> store, BirdEyePlacementSession session) {
        var site = plugin.getCoordinator().getRegistry().findSite(session.getBuildingColonyId());
        if (site.isEmpty()) {
            playerRef.sendMessage(Message.raw("[HyColonies] Colônia não encontrada."));
            return false;
        }
        com.hycolonies.core.building.BuildingType type = com.hycolonies.core.building.BuildingType.valueOf(session.getBuildingType());
        var res = com.hycolonies.core.building.BuildingManager.placeBuilding(
                site.get(), type, session.getBuildingVariant(),
                session.getAnchorX(), session.getAnchorY(), session.getAnchorZ(),
                session.getRotationSteps(), session.isBuildingMirrored(),
                plugin.getCoordinator().getRegistry().getCurrentDay());
        if (!res.success()) {
            playerRef.sendMessage(Message.raw("[HyColonies] " + res.message()));
            return false;
        }
        sessions.cancel(playerRef.getUuid());
        BirdEyeWireframePreview.clear(playerRef);
        protectBody(ref, store, false);
        BirdEyeCameraRig.restoreNormal(playerRef, ref, store);
        com.hycolonies.core.housing.HousingRegistry.reconcile(site.get());
        com.hycolonies.core.housing.HousingRegistry.autoAssign(site.get());
        plugin.saveRegistryQuietly();
        playerRef.sendMessage(Message.raw("[HyColonies] " + res.message()));
        return true;
    }

    /** Cancels placement (button or command), clearing wireframe and restoring normal camera. */
    public String cancel(PlayerRef playerRef, Ref<EntityStore> ref, Store<EntityStore> store) {
        if (playerRef == null) {
            return "[HyColonies] Jogador inválido.";
        }
        Optional<BirdEyePlacementSession> ended = sessions.cancel(playerRef.getUuid());
        BirdEyeWireframePreview.clear(playerRef);
        if (ended.isEmpty()) {
            return "[HyColonies] Você não está no modo de visão aérea.";
        }
        protectBody(ref, store, false);
        BirdEyeCameraRig.restoreNormal(playerRef, ref, store);
        closePlacementPageIfOpen(ref, store);
        String msg = "[HyColonies] Colocação de '" + ended.get().getColonyName()
                + "' cancelada. Câmera normal restaurada.";
        playerRef.sendMessage(Message.raw(msg));
        return msg;
    }

    /** Immediately aborts placement when the player takes damage while in bird's-eye mode. */
    public void cancelOnDamage(PlayerRef playerRef, Ref<EntityStore> ref, Store<EntityStore> store) {
        if (playerRef == null) {
            return;
        }
        Optional<BirdEyePlacementSession> ended = sessions.cancel(playerRef.getUuid());
        BirdEyeWireframePreview.clear(playerRef);
        if (ended.isPresent()) {
            protectBody(ref, store, false);
        BirdEyeCameraRig.restoreNormal(playerRef, ref, store);
            closePlacementPageIfOpen(ref, store);
            playerRef.sendMessage(Message.raw(
                    "[HyColonies] Você recebeu dano! Visão aérea cancelada e camera normal restaurada."
            ));
        }
    }

    /** Called when the player dismisses the placement page (e.g. pressing ESC). */
    public void cancelOnDismiss(PlayerRef playerRef, Ref<EntityStore> ref, Store<EntityStore> store) {
        if (playerRef == null) {
            return;
        }
        Optional<BirdEyePlacementSession> ended = sessions.cancel(playerRef.getUuid());
        BirdEyeWireframePreview.clear(playerRef);
        if (ended.isPresent()) {
            protectBody(ref, store, false);
        BirdEyeCameraRig.restoreNormal(playerRef, ref, store);
            playerRef.sendMessage(Message.raw(
                    "[HyColonies] Colocação de '" + ended.get().getColonyName()
                            + "' cancelada. Câmera normal restaurada."
            ));
        }
    }

    /** Player disconnected: drop session (client is gone). */
    public void onDisconnect(PlayerDisconnectEvent event) {
        if (event == null || event.getPlayerRef() == null) {
            return;
        }
        sessions.cancel(event.getPlayerRef().getUuid());
    }

    /** Server shutdown: clear wireframe and restore normal camera for all active sessions. */
    public void shutdown() {
        List<BirdEyePlacementSession> ended = sessions.cancelAll();
        if (ended.isEmpty()) {
            return;
        }
        Universe universe = Universe.get();
        for (BirdEyePlacementSession session : ended) {
            try {
                PlayerRef playerRef = universe != null ? universe.getPlayer(session.getPlayerId()) : null;
                if (playerRef != null && playerRef.isValid()) {
                    BirdEyeWireframePreview.clear(playerRef);
                    BirdEyeCameraRig.restoreNormal(playerRef, null, null);
                }
            } catch (RuntimeException ignored) {
                // Best effort during shutdown.
            }
        }
    }

    public static String describeValidation(PlacementGroundRules.Check check) {
        return describeValidation(check, (int) PlacementGroundRules.MAX_PLACEMENT_DISTANCE);
    }

    public static String describeValidation(PlacementGroundRules.Check check, int maxRadius) {
        if (check == null || check.ok()) {
            return null;
        }
        return switch (check.verdict()) {
            case NO_TARGET -> "Posição invalida.";
            case OUT_OF_WORLD -> "Altura fora dos limites do mundo ("
                    + PlacementGroundRules.MIN_WORLD_Y + ".." + PlacementGroundRules.MAX_WORLD_Y + ").";
            case TOO_FAR -> "Muito longe do jogador (máximo " + maxRadius + " blocos).";
            case TOO_CLOSE -> "Muito perto de '" + check.conflictName() + "' (mínimo "
                    + (int) PlacementGroundRules.MIN_SITE_SPACING + " blocos).";
            case OK -> null;
        };
    }

    /**
     * Resolves floor Y at {@code (x, z)} while staying inside underground caverns when a ceiling is overhead.
     */
    private static int resolveAnchorFloorY(World world, int x, int z, int referenceY) {
        if (world == null) {
            return referenceY;
        }
        int outdoorSurfaceY = SettlementBuilder.resolveSurfaceY(world, x, z, referenceY);
        if (outdoorSurfaceY > referenceY + 4 && hasOverheadCeiling(world, x, referenceY, z, outdoorSurfaceY)) {
            // Underground / dwarven hall: find local floor near referenceY instead of snapping to mountain top.
            for (int y = Math.min(referenceY + 4, outdoorSurfaceY - 2); y >= Math.max(PlacementGroundRules.MIN_WORLD_Y, referenceY - 8); y--) {
                if (BirdEyeCameraRig.isSolidBlock(world, x, y, z) && !BirdEyeCameraRig.isSolidBlock(world, x, y + 1, z)) {
                    return y + 1;
                }
            }
            return referenceY;
        }
        return outdoorSurfaceY;
    }

    private static boolean hasOverheadCeiling(World world, int x, int referenceY, int z, int upToY) {
        int scanEnd = Math.min(upToY, referenceY + 40);
        for (int y = referenceY + 2; y <= scanEnd; y++) {
            if (BirdEyeCameraRig.isSolidBlock(world, x, y, z)) {
                return true;
            }
        }
        return false;
    }

    private boolean verifyStillHoldingCane(PlayerRef playerRef, Ref<EntityStore> ref, Store<EntityStore> store) {
        HyColoniesConfig cfg = plugin.getConfig();
        if (!cfg.requireCityCane || store == null || ref == null || !ref.isValid()) {
            return true;
        }
        String heldItemId = readHeldItemId(store, ref);
        if (CityCaneTier.isCityCane(heldItemId)) {
            return true;
        }
        Optional<BirdEyePlacementSession> ended = sessions.cancel(playerRef.getUuid());
        BirdEyeWireframePreview.clear(playerRef);
        if (ended.isPresent()) {
            protectBody(ref, store, false);
        BirdEyeCameraRig.restoreNormal(playerRef, ref, store);
            closePlacementPageIfOpen(ref, store);
            playerRef.sendMessage(Message.raw(
                    "[HyColonies] Você trocou de item na mão! Visão aérea cancelada."
            ));
        }
        return false;
    }

    private static String readHeldItemId(Store<EntityStore> store, Ref<EntityStore> ref) {
        if (store == null || ref == null || !ref.isValid()) {
            return null;
        }
        try {
            ItemStack inHand = InventoryComponent.getItemInHand(store, ref);
            if (inHand == null || inHand.isEmpty()) {
                return null;
            }
            return inHand.getItemId();
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static void closePlacementPageIfOpen(Ref<EntityStore> ref, Store<EntityStore> store) {
        if (store == null || ref == null || !ref.isValid()) {
            return;
        }
        try {
            Player player = store.getComponent(ref, Player.getComponentType());
            if (player != null && player.getPageManager().getCustomPage() instanceof BirdEyePlacementPage) {
                player.getPageManager().setPage(ref, store, Page.None);
            }
        } catch (RuntimeException ignored) {
            // Best effort page close.
        }
    }


    private final java.util.Set<java.util.UUID> protectedPlayers = new java.util.HashSet<>();

    private void protectBody(Ref<EntityStore> ref, Store<EntityStore> store, boolean on) {
        if (ref == null || store == null || !ref.isValid()) {
            return;
        }
        try {
            var type = com.hypixel.hytale.server.core.modules.entity.component.Invulnerable.getComponentType();
            boolean already = store.getComponent(ref, type) != null;
            if (on) {
                if (!already) {
                    store.addComponent(ref, type, com.hypixel.hytale.server.core.modules.entity.component.Invulnerable.INSTANCE);
                }
            } else if (already) {
                store.removeComponent(ref, type);
            }
        } catch (RuntimeException ignored) {
        }
    }

    private void revalidateSession(BirdEyePlacementSession session, double playerX, double playerZ) {
        if (session.isBuildingPlacement()) {
            session.setValidationMessage(validateBuildingPlacement(session, playerX, playerZ));
            return;
        }
        List<PlacementGroundRules.SitePoint> existingSites = snapshotExistingSites();
        PlacementGroundRules.Check check = PlacementGroundRules.validate(
                session.toGroundPoint(),
                playerX,
                playerZ,
                session.getMaxRadius(),
                existingSites
        );
        session.setValidationMessage(describeValidation(check, session.getMaxRadius()));
    }

    private String validateBuildingPlacement(BirdEyePlacementSession session, double playerX, double playerZ) {
        double dx = session.getAnchorX() - playerX;
        double dz = session.getAnchorZ() - playerZ;
        if (Math.sqrt(dx * dx + dz * dz) > session.getMaxRadius()) {
            return "Muito longe do jogador (máximo " + session.getMaxRadius() + " blocos).";
        }
        var site = plugin.getCoordinator().getRegistry().findSite(session.getBuildingColonyId());
        if (site.isEmpty()) {
            return "Colônia não encontrada.";
        }
        com.hycolonies.core.building.BuildingType type;
        try {
            type = com.hycolonies.core.building.BuildingType.valueOf(session.getBuildingType());
        } catch (RuntimeException e) {
            return "Tipo de prédio inválido.";
        }
        String locked = com.hycolonies.core.building.BuildingUnlocks.lockReason(site.get(), type);
        if (locked != null) {
            return locked;
        }
        var bp = com.hycolonies.core.building.BlueprintRegistry.getInstance()
                .getBlueprint(type, session.getBuildingVariant())
                .orElse(com.hycolonies.core.building.BlueprintRegistry.getInstance().getDefault(type));
        if (bp == null) {
            return "Nenhum diagrama para este prédio.";
        }
        var box = bp.footprintBounds(session.getAnchorX(), session.getAnchorY(), session.getAnchorZ(), session.getRotationSteps());
        var overlap = com.hycolonies.core.building.BuildingManager.findOverlappingBuilding(site.get(), box, null);
        if (overlap.isPresent()) {
            return "Sobrepoe a área reservada de " + overlap.get().getType().getDisplayName() + ".";
        }
        if (type.isUniquePerColony() && site.get().findTownHall().isPresent()) {
            return "Esta colônia já possui uma " + type.getDisplayName() + ".";
        }
        return null;
    }

    private double[] readPlayerPosition(Ref<EntityStore> ref, Store<EntityStore> store) {
        if (store != null && ref != null && ref.isValid()) {
            TransformComponent tc = store.getComponent(ref, TransformComponent.getComponentType());
            if (tc != null) {
                return new double[]{
                        tc.getPosition().x(),
                        tc.getPosition().y(),
                        tc.getPosition().z()
                };
            }
        }
        return new double[]{0.0, 64.0, 0.0};
    }

    private List<PlacementGroundRules.SitePoint> snapshotExistingSites() {
        List<PlacementGroundRules.SitePoint> out = new ArrayList<>();
        synchronized (plugin) {
            for (ColonySite site : plugin.getCoordinator().getRegistry().getSites()) {
                out.add(new PlacementGroundRules.SitePoint(site.getName(), site.getX(), site.getZ()));
            }
        }
        return out;
    }

    private static ColonySpecialization parseSpecialization(String raw) {
        if (raw == null || raw.isBlank()) {
            return ColonySpecialization.MIXED;
        }
        try {
            return ColonySpecialization.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return ColonySpecialization.MIXED;
        }
    }
}
