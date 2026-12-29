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
            new Shortcut("buildings", "Construir Predio", "Escolher blueprint", "Icons/Icon_Upgrade.png", ColonyAction.ACCESS_UI),
            new Shortcut("plan", "Planta da Cidade", "Mapa com a regiao", "Markers/marker_colony_center_32.png", ColonyAction.ACCESS_UI),
            new Shortcut("warehouse", "Armazem", "Estoque e pedidos", "Icons/Building_Warehouse.png", ColonyAction.ACCESS_UI),
            new Shortcut("colonists", "Colonos", "Moradores e funcoes", "Icons/Icon_Colonist.png", ColonyAction.ACCESS_UI),
            new Shortcut("flag", "Bandeira", "Emblema e cores", "Icons/Event_Milestone.png", ColonyAction.ACCESS_UI),
            new Shortcut("log", "Log de Eventos", "Registro da colonia", "Icons/Event_Alert.png", ColonyAction.ACCESS_UI),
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
            var reg = plugin.getCoordinator().getRegistry();
            String name = "Colonia-" + (reg.getSites().size() + 1);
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
            status = "Nenhuma colonia ativa.";
            refresh(ref, store);
            return;
        }
        if (opt.isPresent()) {
            for (Shortcut s : SHORTCUTS) {
                if (s.action().equals(a) && !allowed(opt.get(), s.permission())) {
                    status = "Seu cargo nao permite abrir: " + s.title() + ".";
                    refresh(ref, store);
                    return;
                }
            }
        }
        switch (a) {
            case "overview" -> player.getPageManager().openCustomPage(ref, store, new HyColoniesOverviewPage(playerRef, plugin, world));
            case "buildings" -> player.getPageManager().openCustomPage(ref, store, new BuildingListPage(playerRef, plugin, world, colonyId));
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
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnBirdEye", EventData.of("Action", "bird_eye"), false);
        commands.clear("#CaneGrid");
        int tier = CityCanePlanningTracker.readHeldCityCane(ref, store).map(t -> t.getTier()).orElse(0);
        ColonySite site = site().orElse(null);
        commands.set("#CaneSummary.Text", (tier > 0 ? "City Cane T" + tier + " equipado" : "Nenhum City Cane equipado")
                + " | Colonia: " + (site == null ? "nenhuma" : site.getName()));
        if (site != null) {
            ColonyFlag f = FlagService.flagOf(site);
            commands.set("#CaneFlagSwatch.Background", f.getPrimary().hex());
            commands.set("#CaneFlagMask.Background", ColonyUiData.emblemMaskFromPages(f.getPattern()));
            commands.set("#CaneColonyName.Text", site.getName() + " - Prefeitura Nv " + site.getTownHallLevel());
            String rank = site.getPermissions().rankLabel(site.getPermissions().rankIdOf(playerRef.getUuid()));
            commands.set("#CaneColonyInfo.Text", "Colonos: " + site.getColonists().size() + " | Predios: "
                    + site.getBuildings().size() + " | Pedidos: " + RequestManager.getOpenRequests(site).size()
                    + (PermissionService.isEnforced(site) ? " | Seu cargo: " + rank : ""));
        } else {
            commands.set("#CaneColonyName.Text", "Nenhuma colonia ativa");
            commands.set("#CaneColonyInfo.Text", "Funde uma colonia com a visao aerea.");
        }

        StringBuilder sb = new StringBuilder();
        for (int row = 0; row < 4; row++) {
            sb.append("Group { Anchor: (Height: 80); LayoutMode: Left; ");
            for (int col = 0; col < 2; col++) {
                Shortcut s = SHORTCUTS[row * 2 + col];
                boolean ok = site != null || s.action().equals("overview") || s.action().equals("refresh");
                ok = ok && allowed(site, s.permission());
                String bg = ok ? "../HyColonies/CardBg.png" : "../HyColonies/BtnSecondary_Disabled.png";
                String titleColor = ok ? "#f5d07a" : "#6e7b8c";
                sb.append("Button #Sc").append(row * 2 + col)
                        .append(" { Anchor: (Width: 280, Height: 72); Style: (Default: (Background: \"").append(bg)
                        .append("\"), Hovered: (Background: \"../HyColonies/CardHoverBg.png\"), Pressed: (Background: \"../HyColonies/CardHoverBg.png\"))); LayoutMode: Left; Padding: (Full: 10); ")
                        .append("Group #ScIcon").append(row * 2 + col).append(" { Anchor: (Width: 40, Height: 40); Background: \"")
                        .append(ColonyUiData.fromPages(s.icon())).append("\"; } ")
                        .append("Group { Anchor: (Width: 10); } ")
                        .append("Group { Anchor: (Width: 200, Height: 50); LayoutMode: Top; Padding: (Top: 6); ")
                        .append("Label #ScTitle").append(row * 2 + col).append(" { Text: \"").append(s.title())
                        .append(ok ? "" : " (bloqueado)").append("\"; Style: (FontSize: 14, RenderBold: true, TextColor: ")
                        .append(titleColor).append("); Anchor: (Height: 22); } ")
                        .append("Label #ScHint").append(row * 2 + col).append(" { Text: \"").append(s.hint())
                        .append("\"; Style: (FontSize: 11, TextColor: #8e9fb3); Anchor: (Height: 18); } } } ");
                sb.append("Group { Anchor: (Width: 12); } ");
            }
            sb.append("} ");
        }
        commands.appendInline("#CaneGrid", sb.toString());
        for (int i = 0; i < SHORTCUTS.length; i++) {
            events.addEventBinding(CustomUIEventBindingType.Activating, "#Sc" + i,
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
