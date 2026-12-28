package com.hycolonies.hytale;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.hytale.ui.ColonistListPage;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.protocol.packets.interface_.CustomPageLifetime;
import com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.entity.entities.player.pages.InteractiveCustomUIPage;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.teleport.Teleport;
import com.hypixel.hytale.server.core.ui.builder.EventData;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3d;

import java.util.List;
import java.util.Locale;

/**
 * Native Hytale 0.8.3 InteractiveCustomUIPage displaying live HyColonies stats,
 * colony cards, simulation tick controls, founding at player location, and teleportation.
 */
public class HyColoniesOverviewPage extends InteractiveCustomUIPage<HyColoniesOverviewPage.ActionEventData> {

    public static final String LAYOUT_PATH = "Pages/HyColoniesOverview.ui";
    private static final int MAX_VISIBLE_ROWS = 5;

    private final HyColoniesPlugin plugin;
    private final World world;

    public HyColoniesOverviewPage(PlayerRef playerRef, HyColoniesPlugin plugin, World world) {
        super(playerRef, CustomPageLifetime.CanDismiss, ActionEventData.CODEC);
        this.plugin = plugin;
        this.world = world;
    }

    @Override
    public void build(
            Ref<EntityStore> ref,
            UICommandBuilder commands,
            UIEventBuilder events,
            Store<EntityStore> store
    ) {
        commands.append(LAYOUT_PATH);
        populateUi(commands, events);
    }

    @Override
    public void handleDataEvent(
            Ref<EntityStore> ref,
            Store<EntityStore> store,
            ActionEventData data
    ) {
        if (data == null || data.action == null) {
            return;
        }
        switch (data.action) {
            case "tick1" -> {
                plugin.getCoordinator().advanceDays(1);
                plugin.saveRegistryQuietly();
                ColonistNameplateSync.syncAllWorldNameplates(world, plugin.getCoordinator().getRegistry());
                refreshPage();
            }
            case "tick5" -> {
                plugin.getCoordinator().advanceDays(5);
                plugin.saveRegistryQuietly();
                ColonistNameplateSync.syncAllWorldNameplates(world, plugin.getCoordinator().getRegistry());
                refreshPage();
            }
            case "found_here" -> {
                TransformComponent tc = store.getComponent(ref, TransformComponent.getComponentType());
                int px = tc != null ? (int) Math.floor(tc.getPosition().x()) : 0;
                int py = tc != null ? (int) Math.floor(tc.getPosition().y()) : 64;
                int pz = tc != null ? (int) Math.floor(tc.getPosition().z()) : 0;
                ColonyWorldRegistry reg = plugin.getCoordinator().getRegistry();
                String name = "Colonia-" + (reg.getSites().size() + 1);
                String id = reg.generateSlugId(name);
                ColonySite created = reg.registerPlayerColony(id, name, px, py, pz, ColonySpecialization.MIXED);
                plugin.materializeColonyNow(world, created, false);
                plugin.saveRegistryQuietly();
                playerRef.sendMessage(Message.raw(
                        "[HyColonies] Colonia '" + created.getName() + "' fundada em (" + px + ", " + py + ", " + pz + ")!"
                ));
                refreshPage();
            }
            case "bird_eye_place" -> {
                ColonyWorldRegistry reg = plugin.getCoordinator().getRegistry();
                String name = "Colonia-" + (reg.getSites().size() + 1);
                plugin.getBirdEyePlacement().begin(playerRef, ref, store, world, name, null);
            }
            case "refresh" -> refreshPage();
            case "colonists" -> {
                if (data.target != null && !data.target.isBlank()) {
                    Player player = store.getComponent(ref, Player.getComponentType());
                    if (player != null) {
                        player.getPageManager().openCustomPage(
                                ref,
                                store,
                                new ColonistListPage(playerRef, plugin, world, data.target)
                        );
                    }
                }
            }
            case "teleport" -> {
                if (data.target != null && !data.target.isBlank()) {
                    plugin.getCoordinator().getRegistry().findSite(data.target).ifPresent(site -> {
                        int surfaceY = SettlementBuilder.resolveSurfaceY(world, site.getX(), site.getZ(), site.getY());
                        Teleport tp = Teleport.createForPlayer(
                                world,
                                new Vector3d(site.getX() + 0.5, surfaceY + 1.5, site.getZ() + 0.5),
                                Rotation3f.ZERO
                        );
                        store.putComponent(ref, Teleport.getComponentType(), tp);
                        playerRef.sendMessage(Message.raw(
                                "[HyColonies] Teleportado para " + site.getName() + " (" + site.getX() + ", " + surfaceY + ", " + site.getZ() + ")."
                        ));
                        close();
                    });
                }
            }
            default -> refreshPage();
        }
    }

    private void refreshPage() {
        UICommandBuilder commands = new UICommandBuilder();
        UIEventBuilder events = new UIEventBuilder();
        populateUi(commands, events);
        sendUpdate(commands, events, false);
    }

    private void populateUi(UICommandBuilder commands, UIEventBuilder events) {
        HyColoniesOverviewSnapshot snapshot = plugin.buildOverviewSnapshot();
        double totalHyCoins = snapshot.colonies().stream()
                .mapToDouble(HyColoniesOverviewSnapshot.ColonyCardView::treasuryHyCoins)
                .sum();

        commands.set("#Summary.Text", String.format(
                Locale.US,
                "Dia %d | Colonias: %d (Ativas: %d, Revivendo: %d) | Caravanas Ativas: %d | Tesouro Total: %.1f HyCoins",
                snapshot.worldDay(),
                snapshot.totalSites(),
                snapshot.thrivingCount(),
                snapshot.revivingCount(),
                snapshot.activeCaravans(),
                totalHyCoins
        ));

        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnTick1",
                EventData.of("Action", "tick1"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnTick5",
                EventData.of("Action", "tick5"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnFoundHere",
                EventData.of("Action", "found_here"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnRefresh",
                EventData.of("Action", "refresh"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnBirdEyePlace",
                EventData.of("Action", "bird_eye_place"), false);

        List<HyColoniesOverviewSnapshot.ColonyCardView> cards = snapshot.colonies();
        for (int i = 0; i < MAX_VISIBLE_ROWS; i++) {
            String rowTextId = "#Row" + i + "Text.Text";
            String btnColId = "#BtnColonists" + i;
            String btnId = "#BtnTp" + i;
            if (i < cards.size()) {
                HyColoniesOverviewSnapshot.ColonyCardView c = cards.get(i);
                commands.set(rowTextId, String.format(
                        Locale.US,
                        "%s [%s] | %s | Pop: %dN/%dC | %.0f HyCoins",
                        c.name(), c.specialization(), c.stage(),
                        c.nativeResidents(), c.colonists(), c.treasuryHyCoins()
                ));
                commands.set(btnColId + ".Visible", true);
                commands.set(btnId + ".Visible", true);
                events.addEventBinding(CustomUIEventBindingType.Activating, btnColId,
                        EventData.of("Action", "colonists").append("Target", c.id()), false);
                events.addEventBinding(CustomUIEventBindingType.Activating, btnId,
                        EventData.of("Action", "teleport").append("Target", c.id()), false);
            } else {
                commands.set(rowTextId, i == 0 ? "Nenhuma colonia registrada. Clique em 'Fundar Aqui'!" : "");
                commands.set(btnColId + ".Visible", false);
                commands.set(btnId + ".Visible", false);
            }
        }
    }

    public static final class ActionEventData {
        public static final BuilderCodec<ActionEventData> CODEC = BuilderCodec.builder(
                        ActionEventData.class,
                        ActionEventData::new
                )
                .append(new KeyedCodec<>("Action", Codec.STRING), (d, v) -> d.action = v, d -> d.action)
                .add()
                .append(new KeyedCodec<>("Target", Codec.STRING), (d, v) -> d.target = v, d -> d.target)
                .add()
                .build();

        public String action;
        public String target;
    }
}
