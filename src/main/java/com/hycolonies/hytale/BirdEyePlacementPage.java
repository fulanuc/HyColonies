package com.hycolonies.hytale;

import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.packets.interface_.CustomPageLifetime;
import com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType;
import com.hypixel.hytale.server.core.entity.entities.player.pages.InteractiveCustomUIPage;
import com.hypixel.hytale.server.core.ui.builder.EventData;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import java.util.Optional;

/**
 * Compact docked UI panel for grid-anchor bird's-eye colony placement.
 * Leaves the center of the viewport clear so the player can inspect the terrain and ground wireframe.
 */
public class BirdEyePlacementPage extends InteractiveCustomUIPage<BirdEyePlacementPage.PlacementEventData> {

    public static final String LAYOUT_PATH = "Pages/HyColoniesPlacement.ui";

    public static final class PlacementEventData {
        public static final BuilderCodec<PlacementEventData> CODEC = BuilderCodec.builder(
                        PlacementEventData.class,
                        PlacementEventData::new
                )
                .append(
                        new KeyedCodec<>("Action", Codec.STRING),
                        (d, v) -> d.action = v,
                        d -> d.action
                )
                .add()
                .build();

        public String action;
    }

    private final HyColoniesPlugin plugin;
    private final World world;
    private boolean handledClose;

    public BirdEyePlacementPage(PlayerRef playerRef, HyColoniesPlugin plugin, World world) {
        super(playerRef, CustomPageLifetime.CanDismiss, PlacementEventData.CODEC);
        this.plugin = plugin;
        this.world = world;
        this.handledClose = false;
    }

    @Override
    public void build(
            Ref<EntityStore> ref,
            UICommandBuilder commands,
            UIEventBuilder events,
            Store<EntityStore> store
    ) {
        commands.append(LAYOUT_PATH);

        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnNorth", EventData.of("Action", "north"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnSouth", EventData.of("Action", "south"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnEast", EventData.of("Action", "east"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnWest", EventData.of("Action", "west"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnStep", EventData.of("Action", "toggle_step"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnRotate", EventData.of("Action", "rotate"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnConfirm", EventData.of("Action", "confirm"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnCancel", EventData.of("Action", "cancel"), false);

        applyState(commands);
    }

    @Override
    public void handleDataEvent(
            Ref<EntityStore> ref,
            Store<EntityStore> store,
            PlacementEventData data
    ) {
        if (data == null || data.action == null) {
            return;
        }
        BirdEyePlacementController controller = plugin.getBirdEyePlacement();
        switch (data.action) {
            case "north" -> handleContinueOrClose(controller.move(playerRef, ref, store, world, BirdEyePlacementSession.Direction.NORTH));
            case "south" -> handleContinueOrClose(controller.move(playerRef, ref, store, world, BirdEyePlacementSession.Direction.SOUTH));
            case "east" -> handleContinueOrClose(controller.move(playerRef, ref, store, world, BirdEyePlacementSession.Direction.EAST));
            case "west" -> handleContinueOrClose(controller.move(playerRef, ref, store, world, BirdEyePlacementSession.Direction.WEST));
            case "toggle_step" -> handleContinueOrClose(controller.toggleStep(playerRef, ref, store));
            case "rotate" -> handleContinueOrClose(controller.rotate(playerRef, ref, store));
            case "confirm" -> {
                boolean finished = controller.confirm(playerRef, ref, store, world);
                if (finished) {
                    handledClose = true;
                    close();
                } else {
                    refreshPanel();
                }
            }
            case "cancel" -> {
                handledClose = true;
                controller.cancel(playerRef, ref, store);
                close();
            }
            default -> {
                // ignore unknown action
            }
        }
    }

    private void handleContinueOrClose(boolean stillActive) {
        if (stillActive) {
            refreshPanel();
        } else {
            handledClose = true;
            close();
        }
    }

    @Override
    public void onDismiss(Ref<EntityStore> ref, Store<EntityStore> store) {
        if (!handledClose) {
            handledClose = true;
            plugin.getBirdEyePlacement().cancelOnDismiss(playerRef, ref, store);
        }
    }

    private void refreshPanel() {
        UICommandBuilder update = new UICommandBuilder();
        applyState(update);
        sendUpdate(update, false);
    }

    private void applyState(UICommandBuilder commands) {
        Optional<BirdEyePlacementSession> active = plugin.getBirdEyePlacement().getSessions().get(playerRef.getUuid());
        if (active.isEmpty()) {
            commands.set("#ColonyNameLabel.Text", "Sessao encerrada");
            commands.set("#CoordsLabel.Text", "Posicao: -");
            commands.set("#MetaLabel.Text", "Rotacao: - | Passo: -");
            commands.set("#StatusLabel.Text", "Nenhuma colocacao ativa");
            return;
        }
        BirdEyePlacementSession session = active.get();
        commands.set("#ColonyNameLabel.Text", session.getColonyName() + " (" + session.getSpecialization().name() + ")");
        commands.set(
                "#CoordsLabel.Text",
                "Posicao: X " + session.getAnchorX() + ", Y " + session.getAnchorY() + ", Z " + session.getAnchorZ()
        );
        String stepUnit = session.getStepSize() == 1 ? "bloco" : "blocos";
        String tierSuffix = session.getCaneTier() != null
                ? "  |  T" + session.getCaneTier().getTier() + " (" + session.getMaxRadius() + "m)"
                : "";
        commands.set(
                "#MetaLabel.Text",
                "Rotacao: " + session.getRotationDegrees() + " deg  |  Passo: " + session.getStepSize() + " " + stepUnit + tierSuffix
        );
        commands.set(
                "#StatusLabel.Text",
                session.isValid() ? "Local valido" : session.getValidationMessage()
        );
        commands.set("#BtnStep.Text", "Passo: " + session.getStepSize());
    }
}
