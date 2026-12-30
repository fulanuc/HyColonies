package com.hycolonies.hytale.ui;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ui.ColonyUiData;
import com.hycolonies.hytale.HyColoniesOverviewPage;
import com.hycolonies.hytale.HyColoniesPlugin;
import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.packets.interface_.CustomPageLifetime;
import com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.pages.InteractiveCustomUIPage;
import com.hypixel.hytale.server.core.ui.builder.EventData;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import java.util.Optional;

/** "Armazém Central": chest capacity, stock by category, pending requests and courier status. */
public class WarehousePage extends InteractiveCustomUIPage<WarehousePage.WarehouseEventData> {

    public static final String LAYOUT_PATH = "Pages/HyColoniesWarehouse.ui";
    public static final String STOCK_ROW_PATH = "Pages/HyColoniesWarehouseStockRow.ui";
    public static final String REQUEST_ROW_PATH = "Pages/HyColoniesWarehouseRequestRow.ui";
    public static final String COURIER_ROW_PATH = "Pages/HyColoniesWarehouseCourierRow.ui";

    private final HyColoniesPlugin plugin;
    private final World world;
    private final String colonyId;
    private ColonyUiData.StockCategory filter = ColonyUiData.StockCategory.ALL;

    public WarehousePage(PlayerRef playerRef, HyColoniesPlugin plugin, World world, String colonyId) {
        super(playerRef, CustomPageLifetime.CanDismiss, WarehouseEventData.CODEC);
        this.plugin = plugin;
        this.world = world;
        this.colonyId = colonyId;
    }

    @Override
    public void build(Ref<EntityStore> ref, UICommandBuilder commands, UIEventBuilder events, Store<EntityStore> store) {
        commands.append(LAYOUT_PATH);
        populate(commands, events);
    }

    @Override
    public void handleDataEvent(Ref<EntityStore> ref, Store<EntityStore> store, WarehouseEventData data) {
        if (data == null || data.action == null) {
            return;
        }
        if (ColonyTabs.isTabAction(data.action)) {
            ColonyTabs.open(data.action, playerRef, plugin, world, colonyId, ref, store);
            return;
        }
        switch (data.action) {
            case "back" -> {
                Player player = store.getComponent(ref, Player.getComponentType());
                if (player != null) {
                    player.getPageManager().openCustomPage(ref, store, new HyColoniesOverviewPage(playerRef, plugin, world));
                } else {
                    close();
                }
                return;
            }
            case "stock_all" -> filter = ColonyUiData.StockCategory.ALL;
            case "stock_construction" -> filter = ColonyUiData.StockCategory.CONSTRUCTION;
            case "stock_food" -> filter = ColonyUiData.StockCategory.FOOD;
            case "stock_tools" -> filter = ColonyUiData.StockCategory.TOOLS;
            case "stock_other" -> filter = ColonyUiData.StockCategory.OTHER;
            default -> {
            }
        }
        refresh();
    }

    private void refresh() {
        UICommandBuilder commands = new UICommandBuilder();
        UIEventBuilder events = new UIEventBuilder();
        populate(commands, events);
        sendUpdate(commands, events, false);
    }

    private void chip(UICommandBuilder commands, String selector, ColonyUiData.StockCategory cat) {
        boolean active = filter == cat;
        commands.set(selector + ".Text", (active ? "> " : "") + cat.getLabel());
    }

    private void populate(UICommandBuilder commands, UIEventBuilder events) {
        ColonyTabs.attach(commands, events, "#WhTabs", ColonyTabs.Tab.WAREHOUSE);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnBack", EventData.of("Action", "back"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnRefresh", EventData.of("Action", "refresh"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#StockAll", EventData.of("Action", "stock_all"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#StockConstruction", EventData.of("Action", "stock_construction"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#StockFood", EventData.of("Action", "stock_food"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#StockTools", EventData.of("Action", "stock_tools"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#StockOther", EventData.of("Action", "stock_other"), false);
        chip(commands, "#StockAll", ColonyUiData.StockCategory.ALL);
        chip(commands, "#StockConstruction", ColonyUiData.StockCategory.CONSTRUCTION);
        chip(commands, "#StockFood", ColonyUiData.StockCategory.FOOD);
        chip(commands, "#StockTools", ColonyUiData.StockCategory.TOOLS);
        chip(commands, "#StockOther", ColonyUiData.StockCategory.OTHER);

        commands.clear("#WhStockRows");
        commands.clear("#WhRequestRows");
        commands.clear("#WhCourierRows");
        Optional<ColonySite> opt = plugin.getCoordinator().getRegistry().findSite(colonyId);
        if (opt.isEmpty()) {
            commands.set("#WhTitle.Text", "Colônia não encontrada");
            return;
        }
        ColonySite site = opt.get();
        String denied = com.hycolonies.hytale.permission.GovernanceCommandSupport.deny(playerRef, colonyId,
                com.hycolonies.core.permission.ColonyAction.ACCESS_UI);
        if (denied != null) {
            commands.set("#WhSummary.Text", denied);
            return;
        }
        ColonyUiData.WarehouseView v = ColonyUiData.warehouse(site, filter);
        commands.set("#WhTitle.Text", "Armazém Central - " + site.getName());
        commands.set("#WhSummary.Text", "Nível " + site.getTownHallLevel() + " | Baus: " + v.chests()
                + " | Capacidade: " + v.usedSlots() + "/" + v.maxSlots() + " slots | Itens: " + v.totalItems()
                + (v.pendingStorage() > 0 ? " | Aguardando espaco: " + v.pendingStorage() : ""));
        commands.set("#WhCapacityText.Text", "Capacidade ocupada: " + v.usedSlots() + "/" + v.maxSlots());
        commands.set("#WhCapacityBar.Value", (float) (v.capacityPct() / 100.0));
        commands.set("#WhCapacityPct.Text", v.capacityPct() + "%");
        commands.set("#WhStockHeader.Text", "Estoque da colônia (" + v.stock().size() + ")");
        commands.set("#WhRequestsHeader.Text", "Pedidos pendentes (" + v.requests().size() + ")");
        int associations = 0;
            for (var wb : site.getBuildings()) {
                if (wb != null && wb.getType() == com.hycolonies.core.building.BuildingType.WAREHOUSE) {
                    associations += com.hycolonies.core.building.JobDefinition.warehouseCourierAssociations(wb.getLevel());
                }
            }
            commands.set("#WhCouriersHeader.Text", "Entregadores associados ("
                    + com.hycolonies.core.request.CourierEngine.warehouseAssociations(site).size() + "/" + associations + ")");

        if (v.stock().isEmpty()) {
            commands.append("#WhStockRows", STOCK_ROW_PATH);
            commands.set("#WhStockRows[0] #StockName.Text", filter == ColonyUiData.StockCategory.ALL
                    ? "O Armazém está vazio." : "Nenhum item nesta categoria.");
        }
        for (int i = 0; i < v.stock().size(); i++) {
            ColonyUiData.StockLine s = v.stock().get(i);
            commands.append("#WhStockRows", STOCK_ROW_PATH);
            String sel = "#WhStockRows[" + i + "]";
            commands.set(sel + " #StockName.Text", s.displayName());
            commands.set(sel + " #StockCategory.Text", s.category().getLabel());
            commands.set(sel + " #StockQty.Text", s.qty() + " un.");
        }
        if (v.requests().isEmpty()) {
            commands.append("#WhRequestRows", REQUEST_ROW_PATH);
            commands.set("#WhRequestRows[0] #ReqTitle.Text", "Nenhum pedido pendente.");
        }
        for (int i = 0; i < v.requests().size(); i++) {
            ColonyUiData.RequestLine r = v.requests().get(i);
            commands.append("#WhRequestRows", REQUEST_ROW_PATH);
            String sel = "#WhRequestRows[" + i + "]";
            commands.set(sel + " #ReqTitle.Text", r.missingQty() + "x " + r.itemName());
            commands.set(sel + " #ReqDetail.Text", r.buildingName() + " | prioridade " + r.priority());
        }
        if (v.couriers().isEmpty()) {
            commands.append("#WhCourierRows", COURIER_ROW_PATH);
            commands.set("#WhCourierRows[0] #CourierName.Text", "Sem entregadores.");
        }
        for (int i = 0; i < v.couriers().size(); i++) {
            ColonyUiData.CourierLine c = v.couriers().get(i);
            commands.append("#WhCourierRows", COURIER_ROW_PATH);
            String sel = "#WhCourierRows[" + i + "]";
            commands.set(sel + " #CourierName.Text", c.courierName());
            commands.set(sel + " #CourierState.Text", c.state() + " | fila " + c.queueSize());
        }
        commands.set("#WhStatus.Text", "Os itens entram e saem pelos baus do Armazém e pelos entregadores.");
    }

    public static final class WarehouseEventData {
        public static final BuilderCodec<WarehouseEventData> CODEC = BuilderCodec.builder(
                        WarehouseEventData.class, WarehouseEventData::new)
                .append(new KeyedCodec<>("Action", Codec.STRING), (d, v) -> d.action = v, d -> d.action).add()
                .build();

        public String action;
    }
}
