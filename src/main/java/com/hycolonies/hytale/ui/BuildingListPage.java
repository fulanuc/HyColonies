package com.hycolonies.hytale.ui;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.BuildingManager;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.FootprintBox;
import com.hycolonies.hytale.HyColoniesOverviewPage;
import com.hycolonies.hytale.HyColoniesPlugin;
import com.hycolonies.hytale.SettlementBuilder;
import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.packets.interface_.CustomPageLifetime;
import com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.pages.InteractiveCustomUIPage;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.ui.builder.EventData;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Colony buildings overview page with Town Hall status, layout/rotation/mirror placement controls,
 * full final-level hologram preview, and per-building management.
 */
public class BuildingListPage extends InteractiveCustomUIPage<BuildingListPage.BuildingListEventData> {

    public static final String LAYOUT_PATH = "Pages/HyColoniesBuildingList.ui";
    public static final String ROW_TEMPLATE_PATH = "Pages/HyColoniesBuildingRow.ui";

    private final HyColoniesPlugin plugin;
    private final World world;
    private final String colonyId;

    private int selectedTypeIdx = 1; // HOUSE by default
    private int selectedVariantIdx = 0;
    private int rotationSteps = 0;
    private boolean mirrored = false;
    private String lastStatus = "";

    public BuildingListPage(PlayerRef playerRef, HyColoniesPlugin plugin, World world, String colonyId) {
        super(playerRef, CustomPageLifetime.CanDismiss, BuildingListEventData.CODEC);
        this.plugin = plugin;
        this.world = world;
        this.colonyId = colonyId;
    }

    @Override
    public void build(
            Ref<EntityStore> ref,
            UICommandBuilder commands,
            UIEventBuilder events,
            Store<EntityStore> store
    ) {
        commands.append(LAYOUT_PATH);
        populate(commands, events);
    }

    @Override
    public void handleDataEvent(Ref<EntityStore> ref, Store<EntityStore> store, BuildingListEventData data) {
        if (data == null || data.action == null) {
            return;
        }
        Optional<ColonySite> optSite = plugin.getCoordinator().getRegistry().findSite(colonyId);
        if (optSite.isEmpty()) {
            close();
            return;
        }
        ColonySite site = optSite.get();

        switch (data.action) {
            case "back" -> {
                if (plugin.getBuildingPreviewRenderer() != null) {
                    plugin.getBuildingPreviewRenderer().clear(playerRef);
                }
                Player player = store.getComponent(ref, Player.getComponentType());
                if (player != null) {
                    player.getPageManager().openCustomPage(ref, store, new HyColoniesOverviewPage(playerRef, plugin, world));
                } else {
                    close();
                }
            }
            case "tick1" -> {
                plugin.getCoordinator().advanceDays(1);
                plugin.saveRegistryQuietly();
                refresh();
            }
            case "cycle_type" -> {
                BuildingType[] all = BuildingType.values();
                selectedTypeIdx = (selectedTypeIdx + 1) % all.length;
                selectedVariantIdx = 0;
                refresh();
            }
            case "cycle_variant" -> {
                List<BuildingBlueprint> variants = BlueprintRegistry.getInstance().getVariants(selectedType());
                if (!variants.isEmpty()) {
                    selectedVariantIdx = (selectedVariantIdx + 1) % variants.size();
                }
                refresh();
            }
            case "rotate" -> {
                rotationSteps = (rotationSteps + 1) % 4;
                refresh();
            }
            case "mirror" -> {
                mirrored = !mirrored;
                refresh();
            }
            case "preview_here" -> {
                int[] pos = readPlayerBlockPos(ref, store, site);
                BuildingBlueprint bp = selectedBlueprint();
                FootprintBox box = bp.footprintBounds(pos[0], pos[1], pos[2], rotationSteps);
                boolean valid = BuildingManager.findOverlappingBuilding(site, box, null).isEmpty()
                        && (!bp.getBuildingType().isUniquePerColony() || site.findTownHall().isEmpty());
                if (plugin.getBuildingPreviewRenderer() != null) {
                    plugin.getBuildingPreviewRenderer().renderPlacementPreview(
                            playerRef, site, bp, pos[0], pos[1], pos[2],
                            rotationSteps, mirrored, valid, site.getBuildings()
                    );
                }
                String lockedPreview = com.hycolonies.core.building.BuildingUnlocks.lockReason(site, bp.getBuildingType());
                lastStatus = lockedPreview != null ? lockedPreview : (valid ? "Preview Nv4 válido" : "Sobrepoe área reservada!");
                refresh();
            }
            case "clear_preview" -> {
                if (plugin.getBuildingPreviewRenderer() != null) {
                    plugin.getBuildingPreviewRenderer().clear(playerRef);
                }
                lastStatus = "Preview limpo";
                refresh();
            }
            case "place_here" -> {
                BuildingBlueprint chosen = selectedBlueprint();
                String locked = com.hycolonies.core.building.BuildingUnlocks.lockReason(site, chosen.getBuildingType());
                if (locked != null) {
                    lastStatus = locked;
                    refresh();
                    return;
                }
                plugin.getBirdEyePlacement().beginBuilding(
                        playerRef, ref, store, world, colonyId,
                        chosen.getBuildingType(), chosen.getVariantId(), rotationSteps, mirrored);
                return;
            }
            case "place_here_legacy" -> {
                int[] pos = readPlayerBlockPos(ref, store, site);
                BuildingBlueprint bp = selectedBlueprint();
                BuildingManager.ActionResult res = BuildingManager.placeBuilding(
                        site,
                        bp.getBuildingType(),
                        bp.getVariantId(),
                        pos[0], pos[1], pos[2],
                        rotationSteps,
                        mirrored,
                        plugin.getCoordinator().getRegistry().getCurrentDay()
                );
                lastStatus = res.success() ? "Posicionado!" : "Bloqueado";
                playerRef.sendMessage(Message.raw("[HyColonies] " + res.message()));
                if (res.success()) {
                    if (plugin.getBuildingPreviewRenderer() != null) {
                        plugin.getBuildingPreviewRenderer().clear(playerRef);
                    }
                    plugin.saveRegistryQuietly();
                }
                refresh();
            }
            case "inspect" -> {
                if (data.buildingId != null && !data.buildingId.isBlank()) {
                    Player player = store.getComponent(ref, Player.getComponentType());
                    if (player != null) {
                        player.getPageManager().openCustomPage(
                                ref, store, new BuildingInspectorPage(playerRef, plugin, world, colonyId, data.buildingId));
                    }
                }
            }
            default -> refresh();
        }
    }

    private BuildingType selectedType() {
        BuildingType[] all = BuildingType.values();
        return all[Math.floorMod(selectedTypeIdx, all.length)];
    }

    private BuildingBlueprint selectedBlueprint() {
        List<BuildingBlueprint> variants = BlueprintRegistry.getInstance().getVariants(selectedType());
        return variants.get(Math.floorMod(selectedVariantIdx, variants.size()));
    }

    private int[] readPlayerBlockPos(Ref<EntityStore> ref, Store<EntityStore> store, ColonySite site) {
        TransformComponent tc = store.getComponent(ref, TransformComponent.getComponentType());
        int px = tc != null ? (int) Math.floor(tc.getPosition().x()) : site.getX();
        int py = tc != null ? (int) Math.floor(tc.getPosition().y()) : site.getY();
        int pz = tc != null ? (int) Math.floor(tc.getPosition().z()) : site.getZ();
        py = SettlementBuilder.resolveSurfaceY(world, px, pz, py);
        return new int[]{px, py, pz};
    }

    private void refresh() {
        UICommandBuilder commands = new UICommandBuilder();
        UIEventBuilder events = new UIEventBuilder();
        populate(commands, events);
        sendUpdate(commands, events, false);
    }

    private void populate(UICommandBuilder commands, UIEventBuilder events) {
        Optional<ColonySite> opt = plugin.getCoordinator().getRegistry().findSite(colonyId);
        if (opt.isEmpty()) {
            commands.set("#ListTitle.Text", "Colônia não encontrada");
            return;
        }
        ColonySite site = opt.get();
        BuildingBlueprint bp = selectedBlueprint();

        commands.set("#ListTitle.Text", "Prédios — " + site.getName());
        commands.set("#ListSummary.Text", String.format(
                Locale.US,
                "Prefeitura Nv %d/4 | Prédios: %d | Ordens ativas: %d",
                site.getTownHallLevel(),
                site.getBuildings().size(),
                site.getBuildOrderQueue().getActiveOrders().size()
        ));
        String locked = com.hycolonies.core.building.BuildingUnlocks.lockReason(site, selectedType());
        commands.set("#BtnCycleType.Text", "Tipo: " + selectedType().getDisplayName()
                + (locked == null ? "" : " — " + locked));
        commands.set("#BtnPlaceHere.Disabled", locked != null);
        commands.set("#BtnPlaceHere.Text", locked == null ? "Posicionar Aqui" : locked);
        commands.set("#BtnCycleVariant.Text", "Planta: " + bp.getDisplayName());
        commands.set("#BtnRotate.Text", "Girar " + (rotationSteps * 90));
        commands.set("#BtnMirror.Text", "Espelho: " + (mirrored ? "S" : "N"));
        commands.set("#PlaceStatus.Text", locked == null ? lastStatus : locked);

        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnBack", EventData.of("Action", "back"));
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnTick1", EventData.of("Action", "tick1"));
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnCycleType", EventData.of("Action", "cycle_type"));
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnCycleVariant", EventData.of("Action", "cycle_variant"));
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnRotate", EventData.of("Action", "rotate"));
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnMirror", EventData.of("Action", "mirror"));
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnPreviewHere", EventData.of("Action", "preview_here"));
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnPlaceHere", EventData.of("Action", "place_here"));
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnClearPreview", EventData.of("Action", "clear_preview"));

        commands.clear("#BuildingRows");
        List<ColonyBuilding> buildings = site.getBuildings();
        commands.set("#EmptyLabel.Visible", buildings.isEmpty());

        for (int i = 0; i < buildings.size(); i++) {
            ColonyBuilding b = buildings.get(i);
            commands.append("#BuildingRows", ROW_TEMPLATE_PATH);
            String rowSel = "#BuildingRows[" + i + "]";
            commands.set(rowSel + " #RowTitle.Text", String.format(
                    Locale.US, "%s (%s) — Nv %d/4",
                    b.getType().getDisplayName(), b.getVariantId(), b.getLevel()
            ));
            String occ = b.getType().isResidential()
                    ? "Moradores: " + b.getResidentColonistIds().size() + "/" + b.getHousingCapacity()
                    : (b.getType().isWorkBuilding()
                            ? "Trabalhadores: " + b.getWorkerColonistIds().size() + "/" + b.getWorkerCapacity()
                            : "Centro da Colônia");
            commands.set(rowSel + " #RowDetails.Text", String.format(
                    Locale.US, "%s | Área %dx%d | (%d, %d) | %s",
                    b.getState().name(), b.getFootprintWidth(), b.getFootprintDepth(),
                    b.getAnchorX(), b.getAnchorZ(), occ
            ));
            int pct = com.hycolonies.core.ui.ColonyUiData.constructionPct(site, b);
            commands.set(rowSel + " #RowIcon.Background", com.hycolonies.core.ui.ColonyUiData.fromUiRoot(
                    com.hycolonies.core.ui.ColonyUiData.buildingIcon(b.getType())));
            commands.set(rowSel + " #RowProgressBar.Value", (float) (pct / 100.0));
            commands.set(rowSel + " #RowProgressText.Text", com.hycolonies.core.ui.ColonyUiData.stateLabel(b) + " " + pct + "%");
            events.addEventBinding(
                    CustomUIEventBindingType.Activating,
                    rowSel + " #BtnInspect",
                    EventData.of("Action", "inspect").append("BuildingId", b.getId())
            );
        }
        int housingRow = buildings.size();
        commands.append("#BuildingRows", ROW_TEMPLATE_PATH);
        String head = "#BuildingRows[" + (housingRow++) + "]";
        commands.set(head + " #RowTitle.Text", "Moradores");
        commands.set(head + " #RowDetails.Text", "Quem mora em cada casa");
        commands.set(head + " #BtnInspect.Text", "");
        for (ColonyBuilding b : buildings) {
            if (b == null || !b.getType().isResidential()) {
                continue;
            }
            var residents = com.hycolonies.core.housing.HousingRegistry.residentsOf(site, b);
            java.util.List<String> names = new java.util.ArrayList<>();
            for (String id : residents) {
                site.findColonist(id).ifPresent(c -> names.add(c.getName()));
            }
            commands.append("#BuildingRows", ROW_TEMPLATE_PATH);
            String sel = "#BuildingRows[" + (housingRow++) + "]";
            commands.set(sel + " #RowTitle.Text", String.format(Locale.US, "Casa (%s) Nv %d — %d/%d",
                    b.getVariantId(), b.getLevel(), names.size(), com.hycolonies.core.housing.HousingRegistry.capacity(b)));
            commands.set(sel + " #RowDetails.Text", names.isEmpty() ? "vazia" : String.join(", ", names));
            commands.set(sel + " #BtnInspect.Text", "Gerenciar");
            events.addEventBinding(CustomUIEventBindingType.Activating, sel + " #BtnInspect",
                    EventData.of("Action", "inspect").append("BuildingId", b.getId()));
        }
        java.util.List<String> homeless = new java.util.ArrayList<>();
        for (var c : com.hycolonies.core.housing.HousingRegistry.homeless(site)) {
            homeless.add(c.getName());
        }
        commands.append("#BuildingRows", ROW_TEMPLATE_PATH);
        String hs = "#BuildingRows[" + housingRow + "]";
        commands.set(hs + " #RowTitle.Text", "Sem casa: " + homeless.size());
        commands.set(hs + " #RowDetails.Text", homeless.isEmpty() ? "ninguém" : String.join(", ", homeless));
        commands.set(hs + " #BtnInspect.Text", "");
    }

    public static final class BuildingListEventData {
        public static final BuilderCodec<BuildingListEventData> CODEC = BuilderCodec.builder(
                        BuildingListEventData.class,
                        BuildingListEventData::new
                )
                .append(new KeyedCodec<>("Action", Codec.STRING), (d, v) -> d.action = v, d -> d.action).add()
                .append(new KeyedCodec<>("BuildingId", Codec.STRING), (d, v) -> d.buildingId = v, d -> d.buildingId).add()
                .build();

        public String action;
        public String buildingId;
    }
}
