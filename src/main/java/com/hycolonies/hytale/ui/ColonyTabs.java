package com.hycolonies.hytale.ui;

import com.hycolonies.core.ColonySite;
import com.hycolonies.hytale.HyColoniesOverviewPage;
import com.hycolonies.hytale.HyColoniesPlugin;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.pages.CustomUIPage;
import com.hypixel.hytale.server.core.ui.builder.EventData;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import java.util.Optional;

/**
 * Shared tab bar (Pages/HyColoniesTabBar.ui) used by the Town Hall screens: Visao Geral, Predios,
 * Colonos, Armazem, Planta, Bandeira, Log. Each page appends the bar into its own container and
 * forwards {@code tab_*} actions here.
 */
public final class ColonyTabs {

    public static final String TAB_BAR_PATH = "Pages/HyColoniesTabBar.ui";

    public enum Tab { OVERVIEW, BUILDINGS, COLONISTS, WAREHOUSE, PLAN, FLAG, LOG }

    private ColonyTabs() {
    }

    public static boolean isTabAction(String action) {
        return action != null && action.startsWith("tab_");
    }

    /** Appends the tab bar into {@code container} and binds every tab. {@code active} is highlighted. */
    public static void attach(UICommandBuilder commands, UIEventBuilder events, String container, Tab active) {
        commands.append(container, TAB_BAR_PATH);
        String p = container + "[0] ";
        bind(events, p + "#TabOverview", "tab_overview");
        bind(events, p + "#TabBuildings", "tab_buildings");
        bind(events, p + "#TabColonists", "tab_colonists");
        bind(events, p + "#TabWarehouse", "tab_warehouse");
        bind(events, p + "#TabPlan", "tab_plan");
        bind(events, p + "#TabFlag", "tab_flag");
        bind(events, p + "#TabLog", "tab_log");
        if (active != null) {
            String sel = switch (active) {
                case OVERVIEW -> "#TabOverview";
                case BUILDINGS -> "#TabBuildings";
                case COLONISTS -> "#TabColonists";
                case WAREHOUSE -> "#TabWarehouse";
                case PLAN -> "#TabPlan";
                case FLAG -> "#TabFlag";
                case LOG -> "#TabLog";
            };
            commands.set(p + sel + ".Text", "> " + label(active));
        }
    }

    private static String label(Tab t) {
        return switch (t) {
            case OVERVIEW -> "Visão Geral";
            case BUILDINGS -> "Prédios";
            case COLONISTS -> "Colonos";
            case WAREHOUSE -> "Armazém";
            case PLAN -> "Planta";
            case FLAG -> "Bandeira";
            case LOG -> "Log";
        };
    }

    private static void bind(UIEventBuilder events, String selector, String action) {
        events.addEventBinding(CustomUIEventBindingType.Activating, selector, EventData.of("Action", action), false);
    }

    public static Optional<ColonySite> site(HyColoniesPlugin plugin, String colonyId) {
        if (colonyId == null) {
            return Optional.empty();
        }
        return plugin.getCoordinator().getRegistry().findSite(colonyId);
    }

    /** Opens the page for a {@code tab_*} action if the player may open colony screens. */
    public static void open(String action, PlayerRef playerRef, HyColoniesPlugin plugin, World world,
                            String colonyId, Ref<EntityStore> ref, Store<EntityStore> store) {
        Player player = store.getComponent(ref, Player.getComponentType());
        if (player == null || action == null) {
            return;
        }
        if (!"tab_overview".equals(action)) {
            String denied = com.hycolonies.hytale.permission.GovernanceCommandSupport.deny(playerRef, colonyId,
                    com.hycolonies.core.permission.ColonyAction.ACCESS_UI);
            if (denied != null) {
                playerRef.sendMessage(Message.raw(denied));
                return;
            }
        }
        CustomUIPage page = switch (action) {
            case "tab_overview" -> new HyColoniesOverviewPage(playerRef, plugin, world);
            case "tab_buildings" -> new BuildingListPage(playerRef, plugin, world, colonyId);
            case "tab_colonists" -> new ColonistListPage(playerRef, plugin, world, colonyId);
            case "tab_warehouse" -> new WarehousePage(playerRef, plugin, world, colonyId);
            case "tab_plan" -> new ColonyMapPage(playerRef, plugin, world, colonyId);
            case "tab_flag" -> new FlagEditorPage(playerRef, plugin, world, colonyId);
            case "tab_log" -> new EventLogPage(playerRef, plugin, world, colonyId);
            default -> null;
        };
        if (page != null) {
            player.getPageManager().openCustomPage(ref, store, page);
        }
    }

    /** Active colony for the overview tabs: first player colony, else first site. */
    public static Optional<ColonySite> activeColony(HyColoniesPlugin plugin) {
        var sites = plugin.getCoordinator().getRegistry().getSites();
        return sites.stream()
                .filter(s -> s.getOriginType() == com.hycolonies.core.SiteOriginType.PLAYER_COLONY)
                .findFirst()
                .or(() -> sites.stream().findFirst());
    }
}
