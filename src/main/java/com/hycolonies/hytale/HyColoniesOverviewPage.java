package com.hycolonies.hytale;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.request.RequestManager;
import com.hycolonies.hytale.ui.BuildingListPage;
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
        caneHeld = com.hycolonies.hytale.preview.CityCanePlanningTracker.readHeldCityCane(ref, store).isPresent();
        populateUi(commands, events);
    }

    private boolean caneHeld;
    private int page = -1;
    private String shownColonyId;

    private java.util.Optional<ColonySite> activeColony() {
        Double x = null, z = null;
        try {
            var transform = playerRef.getTransform();
            if (transform != null && transform.getPosition() != null) {
                x = transform.getPosition().x;
                z = transform.getPosition().z;
            }
        } catch (RuntimeException ignored) {
            // Fall back to an owned colony when the player position is unavailable.
        }
        return com.hycolonies.core.ui.ColonySelector.select(
                plugin.getCoordinator().getRegistry().getSites(), x, z, playerRef.getUuid());
    }

    @Override
    public void handleDataEvent(
            Ref<EntityStore> ref,
            Store<EntityStore> store,
            ActionEventData data
    ) {
        caneHeld = com.hycolonies.hytale.preview.CityCanePlanningTracker.readHeldCityCane(ref, store).isPresent();
        if (data == null || data.action == null) {
            return;
        }
        if (com.hycolonies.hytale.ui.ColonyTabs.isTabAction(data.action)) {
            var active = shownColonyId == null
                    ? activeColony()
                    : plugin.getCoordinator().getRegistry().findSite(shownColonyId).or(this::activeColony);
            if (active.isEmpty()) {
                playerRef.sendMessage(Message.raw("[HyColonies] Nenhuma colônia registrada ainda."));
                return;
            }
            com.hycolonies.hytale.ui.ColonyTabs.open(data.action, playerRef, plugin, world, active.get().getId(), ref, store);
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
                String name = "Colônia-" + (reg.getSites().size() + 1);
                String id = reg.generateSlugId(name);
                ColonySite created = reg.registerPlayerColony(id, name, px, py, pz, ColonySpecialization.MIXED);
                created.setRequestDrivenBuilding(plugin.getConfig().builderUsesRequestSystem);
                com.hycolonies.hytale.permission.GovernanceCommandSupport.recordFounder(created.getName(), playerRef);
                String foundation = plugin.foundColonyByBlueprints(world, created);
                plugin.saveRegistryQuietly();
                playerRef.sendMessage(Message.raw(
                        "[HyColonies] Colônia '" + created.getName() + "' fundada em (" + px + ", " + py + ", " + pz + ")! " + foundation
                ));
                refreshPage();
            }
            case "bird_eye_place" -> {
                if (com.hycolonies.hytale.preview.CityCanePlanningTracker.readHeldCityCane(ref, store).isEmpty()) {
                    playerRef.sendMessage(Message.raw("[HyColonies] Segure o City Cane para fundar uma colônia."));
                    return;
                }
                ColonyWorldRegistry reg = plugin.getCoordinator().getRegistry();
                String name = "Colônia-" + (reg.getSites().size() + 1);
                plugin.getBirdEyePlacement().begin(playerRef, ref, store, world, name, null);
            }
            case "refresh" -> refreshPage();
            case "prev_page" -> {
                page = Math.max(0, page - 1);
                refreshPage();
            }
            case "next_page" -> {
                page = page + 1;
                refreshPage();
            }
            case "buildings" -> {
                if (data.target != null && !data.target.isBlank()) {
                    String denied = com.hycolonies.hytale.permission.GovernanceCommandSupport.deny(playerRef, data.target, com.hycolonies.core.permission.ColonyAction.ACCESS_UI);
                    if (denied != null) {
                        playerRef.sendMessage(Message.raw(denied));
                        return;
                    }
                    Player player = store.getComponent(ref, Player.getComponentType());
                    if (player != null) {
                        player.getPageManager().openCustomPage(
                                ref, store, new BuildingListPage(playerRef, plugin, world, data.target)
                        );
                    }
                }
            }
            case "colonists" -> {
                if (data.target != null && !data.target.isBlank()) {
                    String denied = com.hycolonies.hytale.permission.GovernanceCommandSupport.deny(playerRef, data.target, com.hycolonies.core.permission.ColonyAction.ACCESS_UI);
                    if (denied != null) {
                        playerRef.sendMessage(Message.raw(denied));
                        return;
                    }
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
                        int[] spot = com.hycolonies.core.movement.ColonistGroundResolver.pickSpawnSpot(site, 0, 1);
                        int standY = SettlementBuilder.resolveWalkableGroundY(world, site, spot[0], spot[2], spot[1] - 1);
                        Teleport tp = Teleport.createForPlayer(
                                world,
                                new Vector3d(spot[0] + 0.5, standY + 0.5, spot[2] + 0.5),
                                Rotation3f.ZERO
                        );
                        store.putComponent(ref, Teleport.getComponentType(), tp);
                        playerRef.sendMessage(Message.raw(
                                "[HyColonies] Teleportado para " + site.getName() + " (" + spot[0] + ", " + standY + ", " + spot[2] + ")."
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
                "Dia %d | Colônias: %d (Ativas: %d, Revivendo: %d) | Pedidos Abertos: %d | Caravanas: %d | Tesouro: %.1f HyCoins",
                snapshot.worldDay(),
                snapshot.totalSites(),
                snapshot.thrivingCount(),
                snapshot.revivingCount(),
                plugin.getCoordinator().getRegistry().getSites().stream()
                        .mapToInt(s -> RequestManager.getOpenRequests(s).size()).sum(),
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
        boolean caneHeldNow = caneHeld;
        commands.set("#BtnBirdEyePlace.Disabled", !caneHeldNow);
        if (caneHeldNow) {
            events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnBirdEyePlace",
                    EventData.of("Action", "bird_eye_place"), false);
        }

        var activeColony = activeColony();
        shownColonyId = activeColony.map(ColonySite::getId).orElse(null);
        com.hycolonies.hytale.ui.ColonyTabs.attach(commands, events, "#OverviewTabs",
                com.hycolonies.hytale.ui.ColonyTabs.Tab.OVERVIEW);
        if (activeColony.isPresent()) {
            ColonySite a = activeColony.get();
            com.hycolonies.core.ui.ColonyUiData.OverviewKpis k = com.hycolonies.core.ui.ColonyUiData.kpis(a);
            commands.set("#KpiPopulationLabel.Text", a.getName() + ": população / teto");
            commands.set("#KpiPopulationValue.Text", k.populationText());
            commands.set("#KpiBuildingsValue.Text", k.buildingsActive() + " / " + k.buildingsInProgress());
            commands.set("#KpiMoodValue.Text", k.avgMoodPct() + "%");
            commands.set("#KpiAlertsValue.Text", String.valueOf(k.pendingAlerts()));
        } else {
            commands.set("#KpiPopulationValue.Text", "-");
            commands.set("#KpiBuildingsValue.Text", "-");
            commands.set("#KpiMoodValue.Text", "-");
            commands.set("#KpiAlertsValue.Text", "-");
        }

        List<HyColoniesOverviewSnapshot.ColonyCardView> cards = snapshot.colonies();
        if (page < 0) {
            int selected = -1;
            for (int i = 0; i < cards.size(); i++) {
                if (cards.get(i).id().equals(shownColonyId)) selected = i;
            }
            page = com.hycolonies.core.ui.ColonySelector.pageOf(selected, MAX_VISIBLE_ROWS);
        }
        int pages = com.hycolonies.core.ui.ColonySelector.pageCount(cards.size(), MAX_VISIBLE_ROWS);
        page = Math.max(0, Math.min(page, pages - 1));
        commands.set("#SectionHeader.Text", "Assentamentos Registrados");
        commands.set("#PageLabel.Text", (page + 1) + " / " + pages);
        commands.set("#BtnPrevPage.Disabled", page == 0);
        commands.set("#BtnNextPage.Disabled", page >= pages - 1);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnPrevPage",
                EventData.of("Action", "prev_page"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnNextPage",
                EventData.of("Action", "next_page"), false);
        for (int i = 0; i < MAX_VISIBLE_ROWS; i++) {
            int cardIndex = page * MAX_VISIBLE_ROWS + i;
            String rowTextId = "#Row" + i + "Text.Text";
            String btnBldId = "#BtnBuildings" + i;
            String btnColId = "#BtnColonists" + i;
            String btnId = "#BtnTp" + i;
            if (cardIndex < cards.size()) {
                HyColoniesOverviewSnapshot.ColonyCardView c = cards.get(cardIndex);
                var rowSite = plugin.getCoordinator().getRegistry().findSite(c.id());
                int openReqs = rowSite.map(s -> RequestManager.getOpenRequests(s).size()).orElse(0);
                String popText = rowSite.map(com.hycolonies.core.housing.PopulationCap::format)
                        .orElseGet(() -> String.valueOf(c.nativeResidents() + c.colonists()));
                commands.set(rowTextId, String.format(
                        Locale.US,
                        "%s [%s] | %s | Pop: %s (%dN/%dC) | Pedidos: %d | %.0f HyCoins",
                        c.name(), c.specialization(), c.stage(),
                        popText, c.nativeResidents(), c.colonists(), openReqs, c.treasuryHyCoins()
                ));
                commands.set(btnBldId + ".Visible", true);
                commands.set(btnColId + ".Visible", true);
                commands.set(btnId + ".Visible", true);
                events.addEventBinding(CustomUIEventBindingType.Activating, btnBldId,
                        EventData.of("Action", "buildings").append("Target", c.id()), false);
                events.addEventBinding(CustomUIEventBindingType.Activating, btnColId,
                        EventData.of("Action", "colonists").append("Target", c.id()), false);
                events.addEventBinding(CustomUIEventBindingType.Activating, btnId,
                        EventData.of("Action", "teleport").append("Target", c.id()), false);
            } else {
                commands.set(rowTextId, i == 0 && cards.isEmpty() ? "Nenhuma colônia registrada. Clique em 'Fundar Aqui'!" : "");
                commands.set(btnBldId + ".Visible", false);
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
