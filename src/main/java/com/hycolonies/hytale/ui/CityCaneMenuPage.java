package com.hycolonies.hytale.ui;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.flag.ColonyFlag;
import com.hycolonies.core.flag.FlagService;
import com.hycolonies.core.permission.ColonyAction;
import com.hycolonies.core.permission.PermissionService;
import com.hycolonies.core.request.RequestManager;
import com.hycolonies.core.ui.ColonyUiData;
import com.hycolonies.hytale.HyColoniesOverviewPage;
import com.hycolonies.hytale.HyColoniesPlugin;
import com.hycolonies.hytale.preview.CityCanePlanningTracker;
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

/**
 * Quick menu of the City Cane (/hycolonies menu): tier of the held cane, active colony, and shortcuts
 * to the Town Hall, buildings, colonists, warehouse, city plan, flag editor and event log. Each
 * shortcut is checked against the player's colony permissions before it opens.
 */
public class CityCaneMenuPage extends InteractiveCustomUIPage<CityCaneMenuPage.CaneEventData> {

    public static final String LAYOUT_PATH = "Pages/HyColoniesCaneMenu.ui";

    private record Shortcut(String action, String title, String hint, String icon, ColonyAction permission) {
    }

    private static final Shortcut[] SHORTCUTS = {
            new Shortcut("overview", "Prefeitura", "Resumo e KPIs", "Icons/Building_TownHall.png", ColonyAction.ACCESS_UI),
            new Shortcut("buildings", "Construir Prédio", "Escolher diagrama", "Icons/Icon_Upgrade.png", ColonyAction.ACCESS_UI),
            new Shortcut("plan", "Planta da Cidade", "Mapa com a regiao", "Markers/marker_colony_center_32.png", ColonyAction.ACCESS_UI),
            new Shortcut("warehouse", "Armazém", "Estoque e pedidos", "Icons/Building_Warehouse.png", ColonyAction.ACCESS_UI),
            new Shortcut("colonists", "Colonos", "Moradores e funções", "Icons/Icon_Colonist.png", ColonyAction.ACCESS_UI),
            new Shortcut("flag", "Bandeira", "Emblema e cores", "Icons/Event_Milestone.png", ColonyAction.ACCESS_UI),
            new Shortcut("log", "Log de Eventos", "Registro da colônia", "Icons/Event_Alert.png", ColonyAction.ACCESS_UI),
            new Shortcut("refresh", "Atualizar", "Recarregar o menu", "Icons/Icon_Filter.png", null),
    };

    private final HyColoniesPlugin plugin;
    private final World world;
    private final String colonyId;
    private String status = "Escolha um atalho.";

    public CityCaneMenuPage(PlayerRef playerRef, HyColoniesPlugin plugin, World world, String colonyId) {
        super(playerRef, CustomPageLifetime.CanDismiss, CaneEventData.CODEC);
        this.plugin = plugin;
        this.world = world;
        this.colonyId = colonyId;
    }

    @Override
    public void build(Ref<EntityStore> ref, UICommandBuilder commands, UIEventBuilder events, Store<EntityStore> store) {
        commands.append(LAYOUT_PATH);
        populate(commands, events, ref, store);
    }

    private Optional<ColonySite> site() {
        return colonyId == null ? Optional.empty() : plugin.getCoordinator().getRegistry().findSite(colonyId);
    }

    private boolean allowed(ColonySite site, ColonyAction action) {
        if (site == null || action == null) {
            return true;
        }
        return PermissionService.check(site, PermissionService.Actor.player(playerRef.getUuid(), playerRef.getUsername()),
                action).allowed();
    }

    @Override
    public void handleDataEvent(Ref<EntityStore> ref, Store<EntityStore> store, CaneEventData data) {
        if (data == null || data.action == null) {
            return;
        }
        Player player = store.getComponent(ref, Player.getComponentType());
        String a = data.action;
        if (a.equals("close")) {
            close();
            return;
        }
        if (a.equals("bird_eye")) {
            if (CityCanePlanningTracker.readHeldCityCane(ref, store).isEmpty()) {
                playerRef.sendMessage(com.hypixel.hytale.server.core.Message.raw("[HyColonies] Segure o City Cane para abrir o menu."));
                return;
            }
            var reg = plugin.getCoordinator().getRegistry();
            String name = "Colônia-" + (reg.getSites().size() + 1);
            plugin.getBirdEyePlacement().begin(playerRef, ref, store, world, name, null);
            return;
        }
        if (a.equals("refresh")) {
            refresh(ref, store);
            return;
        }
        if (player == null) {
            return;
        }
        Optional<ColonySite> opt = site();
        if (!a.equals("overview") && opt.isEmpty()) {
            status = "Nenhuma colônia ativa.";
            refresh(ref, store);
            return;
        }
        if (opt.isPresent()) {
            for (Shortcut s : SHORTCUTS) {
                if (s.action().equals(a) && !allowed(opt.get(), s.permission())) {
                    status = "Seu cargo não permite abrir: " + s.title() + ".";
                    refresh(ref, store);
                    return;
                }
            }
        }
        switch (a) {
            case "overview" -> player.getPageManager().openCustomPage(ref, store, new HyColoniesOverviewPage(playerRef, plugin, world));
            case "buildings" -> {
                String chosen = colonyId;
                var tc = store.getComponent(ref, com.hypixel.hytale.server.core.modules.entity.component.TransformComponent.getComponentType());
                double px = tc != null ? tc.getPosition().x() : 0;
                double pz = tc != null ? tc.getPosition().z() : 0;
                var near = com.hycolonies.core.building.CaneColonyChoice.choose(null, plugin.getCoordinator().getRegistry().getSites(), px, pz);
                if (near != null) {
                    chosen = near.getId();
                }
                var variants = com.hycolonies.core.building.BlueprintRegistry.getInstance().getVariants(com.hycolonies.core.building.BuildingType.HOUSE);
                String variant = variants.isEmpty() ? null : variants.get(0).getVariantId();
                plugin.getBirdEyePlacement().beginBuilding(playerRef, ref, store, world, chosen,
                        com.hycolonies.core.building.BuildingType.HOUSE, variant, 0, false);
            }
            case "colonists" -> player.getPageManager().openCustomPage(ref, store, new ColonistListPage(playerRef, plugin, world, colonyId));
            case "warehouse" -> player.getPageManager().openCustomPage(ref, store, new WarehousePage(playerRef, plugin, world, colonyId));
            case "plan" -> player.getPageManager().openCustomPage(ref, store, new ColonyMapPage(playerRef, plugin, world, colonyId));
            case "flag" -> player.getPageManager().openCustomPage(ref, store, new FlagEditorPage(playerRef, plugin, world, colonyId));
            case "log" -> player.getPageManager().openCustomPage(ref, store, new EventLogPage(playerRef, plugin, world, colonyId));
            default -> refresh(ref, store);
        }
    }

    private void refresh(Ref<EntityStore> ref, Store<EntityStore> store) {
        UICommandBuilder commands = new UICommandBuilder();
        UIEventBuilder events = new UIEventBuilder();
        populate(commands, events, ref, store);
        sendUpdate(commands, events, false);
    }

    private void populate(UICommandBuilder commands, UIEventBuilder events, Ref<EntityStore> ref, Store<EntityStore> store) {
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnClose", EventData.of("Action", "close"), false);
        boolean caneHeld = CityCanePlanningTracker.readHeldCityCane(ref, store).isPresent();
        commands.set("#BtnBirdEye.Disabled", !caneHeld);
        if (caneHeld) {
            events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnBirdEye", EventData.of("Action", "bird_eye"), false);
        }
        commands.clear("#CaneGrid");
        int tier = CityCanePlanningTracker.readHeldCityCane(ref, store).map(t -> t.getTier()).orElse(0);
        ColonySite site = site().orElse(null);
        commands.set("#CaneSummary.Text", (tier > 0 ? "City Cane T" + tier + " equipado" : "Nenhum City Cane equipado")
                + " | Colônia: " + (site == null ? "nenhuma" : site.getName()));
        if (site != null) {
            ColonyFlag f = FlagService.flagOf(site);
            commands.set("#CaneFlagSwatch.Background", f.getPrimary().hex());
            commands.set("#CaneFlagMask.Background", ColonyUiData.emblemMaskFromPages(f.getPattern()));
            commands.set("#CaneColonyName.Text", site.getName() + " - Prefeitura Nv " + site.getTownHallLevel());
            String rank = site.getPermissions().rankLabel(site.getPermissions().rankIdOf(playerRef.getUuid()));
            commands.set("#CaneColonyInfo.Text", "Colonos: " + site.getColonists().size() + "/" + com.hycolonies.core.housing.PopulationCap.of(site) + " | Prédios: "
                    + site.getBuildings().size() + " | Pedidos: " + RequestManager.getOpenRequests(site).size()
                    + (PermissionService.isEnforced(site) ? " | Seu cargo: " + rank : ""));
        } else {
            commands.set("#CaneColonyName.Text", "Nenhuma colônia ativa");
            commands.set("#CaneColonyInfo.Text", "Funde uma colônia com a visão aérea.");
        }

        commands.appendInline("#CaneGrid",
                "Group #CaneRow0 { Anchor: (Height: 80); LayoutMode: Left; } "
                        + "Group #CaneRow1 { Anchor: (Height: 80); LayoutMode: Left; } "
                        + "Group #CaneRow2 { Anchor: (Height: 80); LayoutMode: Left; } "
                        + "Group #CaneRow3 { Anchor: (Height: 80); LayoutMode: Left; } ");
        int[] inRow = new int[4];
        for (int i = 0; i < SHORTCUTS.length; i++) {
            Shortcut s = SHORTCUTS[i];
            int row = i / 2;
            boolean ok = site != null || s.action().equals("overview") || s.action().equals("refresh");
            ok = ok && allowed(site, s.permission());
            String rowSel = "#CaneGrid #CaneRow" + row;
            commands.append(rowSel, "Pages/HyColoniesCaneShortcutCell.ui");
            String cell = rowSel + "[" + inRow[row] + "]";
            inRow[row]++;
            commands.set(cell + " #ScIcon.Background", "HyColonies/" + s.icon());
            commands.set(cell + " #ScTitle.Text", s.title() + (ok ? "" : " (bloqueado)"));
            commands.set(cell + " #ScHint.Text", s.hint());
        }
        int[] bindRow = new int[4];
        for (int i = 0; i < SHORTCUTS.length; i++) {
            int row = i / 2;
            String cell = "#CaneGrid #CaneRow" + row + "[" + bindRow[row] + "]";
            bindRow[row]++;
            events.addEventBinding(CustomUIEventBindingType.Activating, cell,
                    EventData.of("Action", SHORTCUTS[i].action()), false);
        }
        commands.set("#CaneStatus.Text", status);
    }

    public static final class CaneEventData {
        public static final BuilderCodec<CaneEventData> CODEC = BuilderCodec.builder(
                        CaneEventData.class, CaneEventData::new)
                .append(new KeyedCodec<>("Action", Codec.STRING), (d, v) -> d.action = v, d -> d.action).add()
                .build();

        public String action;
    }
}
