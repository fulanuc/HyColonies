package com.hycolonies.hytale.ui;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildOrder;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.BuildingManager;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.hytale.CityCaneTier;
import com.hycolonies.hytale.HyColoniesPlugin;
import com.hycolonies.hytale.SettlementBuilder;
import com.hycolonies.hytale.preview.CityCanePlanningTracker;
import com.hycolonies.hytale.preview.DisplayDebugBuildingPreviewRenderer;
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
 * Detailed building management UI: level, next-level requirements (incl. City Cane tier & materials),
 * Upgrade/Repair actions, work order progress, and Residents/Workers hire & fire controls.
 */
public class BuildingInspectorPage extends InteractiveCustomUIPage<BuildingInspectorPage.InspectorEventData> {

    public static final String LAYOUT_PATH = "Pages/HyColoniesBuildingInspector.ui";
    public static final String ROW_TEMPLATE_PATH = "Pages/HyColoniesBuildingRow.ui";

    private final HyColoniesPlugin plugin;
    private final World world;
    private final String colonyId;
    private final String buildingId;
    private String feedback = "";

    public BuildingInspectorPage(
            PlayerRef playerRef,
            HyColoniesPlugin plugin,
            World world,
            String colonyId,
            String buildingId
    ) {
        super(playerRef, CustomPageLifetime.CanDismiss, InspectorEventData.CODEC);
        this.plugin = plugin;
        this.world = world;
        this.colonyId = colonyId;
        this.buildingId = buildingId;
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
    public void handleDataEvent(Ref<EntityStore> ref, Store<EntityStore> store, InspectorEventData data) {
        if (data == null || data.action == null) {
            return;
        }
        Optional<ColonySite> optSite = plugin.getCoordinator().getRegistry().findSite(colonyId);
        if (optSite.isEmpty()) {
            close();
            return;
        }
        ColonySite site = optSite.get();
        Optional<ColonyBuilding> optB = site.findBuilding(buildingId);
        if (optB.isEmpty()) {
            close();
            return;
        }
        ColonyBuilding building = optB.get();

        switch (data.action) {
            case "back" -> {
                Player player = store.getComponent(ref, Player.getComponentType());
                if (player != null) {
                    player.getPageManager().openCustomPage(
                            ref, store, new BuildingListPage(playerRef, plugin, world, colonyId));
                } else {
                    close();
                }
            }
            case "upgrade" -> {
                int heldTier = CityCanePlanningTracker.readHeldCityCane(ref, store)
                        .map(CityCaneTier::getTier)
                        .orElse(0);
                BuildingManager.ActionResult res = BuildingManager.requestUpgrade(
                        plugin.getCoordinator().getRegistry(),
                        plugin.getCoordinator().getGrowthGovernor(),
                        site,
                        buildingId,
                        heldTier,
                        SettlementBuilder.createWorldBlockReader(world),
                        plugin.getCoordinator().getRegistry().getCurrentDay()
                );
                feedback = res.message();
                playerRef.sendMessage(Message.raw("[HyColonies] " + res.message()));
                if (res.success()) {
                    plugin.saveRegistryQuietly();
                }
                refresh();
            }
            case "repair" -> {
                BuildingManager.ActionResult res = BuildingManager.requestRepair(
                        site, buildingId, plugin.getCoordinator().getRegistry().getCurrentDay());
                feedback = res.message();
                playerRef.sendMessage(Message.raw("[HyColonies] " + res.message()));
                if (res.success()) {
                    plugin.saveRegistryQuietly();
                }
                refresh();
            }
            case "flash_final" -> {
                if (plugin.getBuildingPreviewRenderer() != null) {
                    plugin.getBuildingPreviewRenderer().flashReservedAreaPreview(
                            playerRef, building, DisplayDebugBuildingPreviewRenderer.DEFAULT_FLASH_SECONDS);
                }
                feedback = "Preview do nível final (Nv 4) exibido por 5 segundos.";
                refresh();
            }
            case "tick1" -> {
                plugin.getCoordinator().advanceDays(1);
                // If building completed an order, materialize its new level in world
                if (building.getLevel() > 0 && building.getState() == ColonyBuilding.State.ACTIVE) {
                    BuildingBlueprint bp = BlueprintRegistry.getInstance()
                            .getBlueprint(building.getType(), building.getVariantId())
                            .orElse(BlueprintRegistry.getInstance().getDefault(building.getType()));
                    plugin.getSettlementBuilder().materializeBuilding(world, building, bp, building.getLevel());
                }
                plugin.saveRegistryQuietly();
                refresh();
            }
            case "recruit" -> {
                if (data.colonistId != null && building.getType().isTavern()) {
                    var res = com.hycolonies.hytale.TavernRecruitment.recruit(
                            plugin, playerRef, world, ref, store, site, buildingId, data.colonistId);
                    feedback = res.message();
                    playerRef.sendMessage(Message.raw("[HyColonies] " + res.message()));
                }
                refresh();
            }
            case "hire" -> {
                if (data.colonistId != null) {
                    BuildingManager.ActionResult res = BuildingManager.hireWorker(site, buildingId, data.colonistId);
                    feedback = res.message();
                    plugin.saveRegistryQuietly();
                }
                refresh();
            }
            case "fire" -> {
                if (data.colonistId != null) {
                    BuildingManager.ActionResult res = BuildingManager.fireWorker(site, data.colonistId);
                    feedback = res.message();
                    plugin.saveRegistryQuietly();
                }
                refresh();
            }
            case "house" -> {
                if (data.colonistId != null) {
                    feedback = com.hycolonies.core.housing.HousingRegistry.assign(site, buildingId, data.colonistId, false);
                    plugin.saveRegistryQuietly();
                }
                refresh();
            }
            case "bring" -> {
                if (data.colonistId != null) {
                    feedback = com.hycolonies.core.housing.HousingRegistry.assign(site, buildingId, data.colonistId, true);
                    plugin.saveRegistryQuietly();
                }
                refresh();
            }
            case "unhouse" -> {
                if (data.colonistId != null) {
                    feedback = com.hycolonies.core.housing.HousingRegistry.unassign(site, data.colonistId, "jogador");
                    plugin.saveRegistryQuietly();
                }
                refresh();
            }
            default -> refresh();
        }
    }

    private void refresh() {
        UICommandBuilder commands = new UICommandBuilder();
        UIEventBuilder events = new UIEventBuilder();
        populate(commands, events);
        sendUpdate(commands, events, false);
    }

    private void populate(UICommandBuilder commands, UIEventBuilder events) {
        Optional<ColonySite> optSite = plugin.getCoordinator().getRegistry().findSite(colonyId);
        if (optSite.isEmpty()) {
            return;
        }
        ColonySite site = optSite.get();
        Optional<ColonyBuilding> optB = site.findBuilding(buildingId);
        if (optB.isEmpty()) {
            return;
        }
        ColonyBuilding b = optB.get();

        commands.set("#BldTitle.Text", b.getType().getDisplayName() + " — Nível " + b.getLevel() + "/4");
        commands.set("#BldSubtitle.Text", String.format(
                Locale.US, "Planta: %s | Área reservada: %dx%d | Pos: (%d, %d, %d) | Estado: %s",
                b.getVariantId(), b.getFootprintWidth(), b.getFootprintDepth(),
                b.getAnchorX(), b.getAnchorY(), b.getAnchorZ(), b.getState().name()
        ));
        commands.set("#RequirementsText.Text", BuildingManager.formatRequirementsSummary(site, b));

        Optional<BuildOrder> activeOrder = site.getBuildOrderQueue().getActiveOrderForBuilding(b.getId());
        if (activeOrder.isPresent()) {
            BuildOrder ord = activeOrder.get();
            String extra = ord.getBlockedReason() != null ? " [" + ord.getBlockedReason() + "]" : "";
            commands.set("#OrderStatusText.Text", String.format(
                    Locale.US, "Ordem %s Nv %d->%d: %s (%.0f%%)%s",
                    ord.getOrderType(), ord.getFromLevel(), ord.getToLevel(),
                    ord.getStage().getLabel(), ord.getOverallProgress() * 100.0, extra
            ));
        } else if (b.getBlockedReason() != null) {
            commands.set("#OrderStatusText.Text", "BLOQUEADO: " + b.getBlockedReason());
        } else {
            commands.set("#OrderStatusText.Text", "Ordem de obra: nenhuma pendente.");
        }
        commands.set("#FeedbackText.Text", feedback);

        int pct = com.hycolonies.core.ui.ColonyUiData.constructionPct(site, b);
        commands.set("#BldIcon.Background", com.hycolonies.core.ui.ColonyUiData.fromUiRoot(
                com.hycolonies.core.ui.ColonyUiData.buildingIcon(b.getType())));
        commands.set("#BldTypeText.Text", b.getType().getDisplayName() + " | " + com.hycolonies.core.ui.ColonyUiData.stateLabel(b));
        commands.set("#BldProgressText.Text", "Progresso da obra: " + pct + "%");
        commands.set("#BldProgressBar.Value", (float) (pct / 100.0));
        commands.clear("#MaterialRows");
        java.util.List<com.hycolonies.core.ui.ColonyUiData.MaterialLine> mats = com.hycolonies.core.ui.ColonyUiData.materials(site, b);
        if (mats.isEmpty()) {
            commands.append("#MaterialRows", "Pages/HyColoniesMaterialRow.ui");
            commands.set("#MaterialRows[0] #MatName.Text", "Nenhuma obra em andamento.");
        }
        for (int mi = 0; mi < mats.size(); mi++) {
            com.hycolonies.core.ui.ColonyUiData.MaterialLine m = mats.get(mi);
            commands.append("#MaterialRows", "Pages/HyColoniesMaterialRow.ui");
            String ms = "#MaterialRows[" + mi + "]";
            commands.set(ms + " #MatName.Text", (m.satisfied() ? "[ok] " : "[falta] ") + m.materialName());
            commands.set(ms + " #MatQty.Text", m.currentQty() + "/" + m.requiredQty());
        }

        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnBack", EventData.of("Action", "back"));
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnUpgrade", EventData.of("Action", "upgrade"));
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnRepair", EventData.of("Action", "repair"));
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnFlashFinal", EventData.of("Action", "flash_final"));
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnTick1", EventData.of("Action", "tick1"));

        commands.clear("#RosterRows");
        int rowIndex = 0;

        if (b.getType().isWorkBuilding()) {
            commands.set("#RosterHeader.Text", "Trabalhadores (" + b.getWorkerColonistIds().size() + "/" + b.getWorkerCapacity() + ")");
            for (String cid : b.getWorkerColonistIds()) {
                Optional<ColonistRecord> optCol = site.findColonist(cid);
                if (optCol.isEmpty()) continue;
                ColonistRecord col = optCol.get();
                commands.append("#RosterRows", ROW_TEMPLATE_PATH);
                String sel = "#RosterRows[" + (rowIndex++) + "]";
                commands.set(sel + " #RowTitle.Text", col.getName() + " (" + ColonistRecord.roleDisplayName(col.getRole()) + ")");
                commands.set(sel + " #RowDetails.Text", "Nv " + col.getOverallLevel() + " | Empregado aqui");
                commands.set(sel + " #BtnInspect.Text", "Demitir");
                events.addEventBinding(CustomUIEventBindingType.Activating, sel + " #BtnInspect",
                        EventData.of("Action", "fire").append("ColonistId", col.getId()));
            }
            if (b.getRemainingWorkerSlots() > 0) {
                List<ColonistRecord> candidates = BuildingManager.listCandidatesForBuilding(site, b.getId());
                int limit = Math.min(5, candidates.size());
                for (int i = 0; i < limit; i++) {
                    ColonistRecord col = candidates.get(i);
                    commands.append("#RosterRows", ROW_TEMPLATE_PATH);
                    String sel = "#RosterRows[" + (rowIndex++) + "]";
                    commands.set(sel + " #RowTitle.Text", "Candidato: " + col.getName());
                    commands.set(sel + " #RowDetails.Text", "Atual: " + ColonistRecord.roleDisplayName(col.getRole()) + " | Nv " + col.getOverallLevel());
                    commands.set(sel + " #BtnInspect.Text", "Contratar");
                    events.addEventBinding(CustomUIEventBindingType.Activating, sel + " #BtnInspect",
                            EventData.of("Action", "hire").append("ColonistId", col.getId()));
                }
            }
        } else if (b.getType().isResidential()) {
            if (b.getType().isTavern()) {
                long day = plugin.getCoordinator().getRegistry().getCurrentDay();
                for (var v : com.hycolonies.core.tavern.TavernVisitors.visitorsOf(site, b.getId())) {
                    commands.append("#RosterRows", "Pages/HyColoniesVisitorRow.ui");
                    String sel = "#RosterRows[" + (rowIndex++) + "]";
                    String blocked = com.hycolonies.core.tavern.TavernVisitors.blockedReason(site, v.getId(), day);
                    commands.set(sel + " #RowTitle.Text", v.getName() + " • Visitante");
                    commands.set(sel + " #RowDetails.Text", ColonistRecord.roleDisplayName(v.getRole())
                            + " | Nv " + v.getLevel() + " | Custo: " + v.cost() + " pães/comidas cozidas | Sai em "
                            + Math.max(0, v.getLeaveDay() - day) + " dia(s)");
                    commands.set(sel + " #RowBlocked.Text", blocked == null ? ""
                            : com.hycolonies.core.tavern.TavernVisitors.shortBlockedReason(site, v.getId(), day));
                    commands.set(sel + " #BtnInspect.Text", "Recrutar");
                    events.addEventBinding(CustomUIEventBindingType.Activating, sel + " #BtnInspect",
                            EventData.of("Action", "recruit").append("ColonistId", v.getId()));
                }
            }
            var residents = com.hycolonies.core.housing.HousingRegistry.residentsOf(site, b);
            commands.set("#RosterHeader.Text", "Moradores (" + residents.size() + "/" + com.hycolonies.core.housing.HousingRegistry.capacity(b) + ")"
                    + (b.getType().isTavern()
                    ? " | Visitantes (" + com.hycolonies.core.tavern.TavernVisitors.visitorsOf(site, b.getId()).size()
                    + "/" + com.hycolonies.core.tavern.TavernVisitors.visitorLimit(b) + ")"
                    : ""));
            for (String cid : residents) {
                ColonistRecord col = site.findColonist(cid).orElse(null);
                if (col == null) continue;
                commands.append("#RosterRows", ROW_TEMPLATE_PATH);
                String sel = "#RosterRows[" + (rowIndex++) + "]";
                commands.set(sel + " #RowTitle.Text", col.getName());
                commands.set(sel + " #RowDetails.Text", ColonistRecord.roleDisplayName(col.getRole()) + " | Morador");
                commands.set(sel + " #BtnInspect.Text", "Tirar");
                events.addEventBinding(CustomUIEventBindingType.Activating, sel + " #BtnInspect",
                        EventData.of("Action", "unhouse").append("ColonistId", col.getId()));
            }
            for (ColonistRecord col : site.getColonists()) {
                if (col == null || residents.contains(col.getId())) continue;
                boolean homeless = com.hycolonies.core.housing.HousingRegistry.homeless(site).contains(col);
                commands.append("#RosterRows", ROW_TEMPLATE_PATH);
                String sel = "#RosterRows[" + (rowIndex++) + "]";
                commands.set(sel + " #RowTitle.Text", (homeless ? "Sem casa: " : "Mora em outra casa: ") + col.getName());
                commands.set(sel + " #RowDetails.Text", ColonistRecord.roleDisplayName(col.getRole()));
                commands.set(sel + " #BtnInspect.Text", homeless ? "Alocar" : "Trazer");
                events.addEventBinding(CustomUIEventBindingType.Activating, sel + " #BtnInspect",
                        EventData.of("Action", homeless ? "house" : "bring").append("ColonistId", col.getId()));
                if (rowIndex >= 12) break;
            }
        } else {
            commands.set("#RosterHeader.Text", "Prefeitura — Centro Administrativo da Colônia");
        }
    }

    public static final class InspectorEventData {
        public static final BuilderCodec<InspectorEventData> CODEC = BuilderCodec.builder(
                        InspectorEventData.class,
                        InspectorEventData::new
                )
                .append(new KeyedCodec<>("Action", Codec.STRING), (d, v) -> d.action = v, d -> d.action).add()
                .append(new KeyedCodec<>("ColonistId", Codec.STRING), (d, v) -> d.colonistId = v, d -> d.colonistId).add()
                .build();

        public String action;
        public String colonistId;
    }
}
