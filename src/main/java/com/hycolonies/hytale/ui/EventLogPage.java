package com.hycolonies.hytale.ui;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.eventlog.ColonyEventCategory;
import com.hycolonies.core.eventlog.ColonyEventEntry;
import com.hycolonies.core.eventlog.ColonyEventLog;
import com.hycolonies.core.eventlog.ColonyEventObserver;
import com.hycolonies.core.permission.ColonyAction;
import com.hycolonies.core.permission.PermissionService;
import com.hycolonies.hytale.HyColoniesOverviewPage;
import com.hycolonies.hytale.HyColoniesPlugin;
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
import java.util.Optional;

/** Town Hall "Registro de eventos" page: newest-first, paged, filterable by category. */
public class EventLogPage extends InteractiveCustomUIPage<EventLogPage.LogEventData> {

    public static final String LAYOUT_PATH = "Pages/HyColoniesEventLog.ui";
    public static final String ROW_TEMPLATE_PATH = "Pages/HyColoniesEventLogRow.ui";
    private static final int PAGE_SIZE = 12;

    private final HyColoniesPlugin plugin;
    private final World world;
    private final String colonyId;
    private int page = 1;
    private com.hycolonies.core.ui.ColonyUiData.LogFilter filter = com.hycolonies.core.ui.ColonyUiData.LogFilter.ALL;

    public EventLogPage(PlayerRef playerRef, HyColoniesPlugin plugin, World world, String colonyId) {
        super(playerRef, CustomPageLifetime.CanDismiss, LogEventData.CODEC);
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
    public void handleDataEvent(Ref<EntityStore> ref, Store<EntityStore> store, LogEventData data) {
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
            case "prev" -> page = Math.max(1, page - 1);
            case "next" -> page = page + 1;
            case "category" -> {
                var all = com.hycolonies.core.ui.ColonyUiData.LogFilter.values();
                filter = all[(filter.ordinal() + 1) % all.length];
                page = 1;
            }
            case "filter_all" -> { filter = com.hycolonies.core.ui.ColonyUiData.LogFilter.ALL; page = 1; }
            case "filter_build" -> { filter = com.hycolonies.core.ui.ColonyUiData.LogFilter.BUILD; page = 1; }
            case "filter_colonist" -> { filter = com.hycolonies.core.ui.ColonyUiData.LogFilter.COLONIST; page = 1; }
            case "filter_resource" -> { filter = com.hycolonies.core.ui.ColonyUiData.LogFilter.RESOURCE; page = 1; }
            case "filter_alert" -> { filter = com.hycolonies.core.ui.ColonyUiData.LogFilter.ALERT; page = 1; }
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

    private void populate(UICommandBuilder commands, UIEventBuilder events) {
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnBack", EventData.of("Action", "back"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnPrev", EventData.of("Action", "prev"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnNext", EventData.of("Action", "next"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnCategory", EventData.of("Action", "category"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnRefresh", EventData.of("Action", "refresh"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#FilterAll", EventData.of("Action", "filter_all"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#FilterBuild", EventData.of("Action", "filter_build"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#FilterColonist", EventData.of("Action", "filter_colonist"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#FilterResource", EventData.of("Action", "filter_resource"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#FilterAlert", EventData.of("Action", "filter_alert"), false);

        Optional<ColonySite> opt = plugin.getCoordinator().getRegistry().findSite(colonyId);
        if (opt.isEmpty()) {
            commands.set("#LogSummary.Text", "Colonia nao encontrada: " + colonyId);
            return;
        }
        ColonySite site = opt.get();
        PermissionService.Decision d = PermissionService.check(site,
                PermissionService.Actor.player(playerRef.getUuid(), playerRef.getUsername()), ColonyAction.ACCESS_UI);
        if (!d.allowed()) {
            commands.set("#LogSummary.Text", d.reason());
            playerRef.sendMessage(Message.raw("[HyColonies] " + d.reason()));
            return;
        }
        ColonyEventObserver.get().observe(plugin.getCoordinator().getRegistry());
        ColonyEventLog log = site.getEventLog();
        List<ColonyEventEntry> filtered = com.hycolonies.core.ui.ColonyUiData.filterLog(log, filter);
        for (com.hycolonies.core.ui.ColonyUiData.LogFilter f : com.hycolonies.core.ui.ColonyUiData.LogFilter.values()) {
            boolean active = f == filter;
            commands.set(f.getSelector() + ".Text", (active ? "> " : "") + f.getLabel() + " ("
                    + com.hycolonies.core.ui.ColonyUiData.filterLog(log, f).size() + ")");
        }
        int pages = ColonyEventLog.pageCount(filtered.size(), PAGE_SIZE);
        page = Math.max(1, Math.min(page, pages));
        commands.set("#LogTitle.Text", "Prefeitura de " + site.getName() + " - Registro de eventos");
        commands.set("#LogSummary.Text", "Dia " + plugin.getCoordinator().getRegistry().getCurrentDay()
                + " | Pagina " + page + "/" + pages + " | " + filtered.size() + " registro(s)");
        commands.set("#BtnCategory.Text", "Filtro: " + filter.getLabel());
        String rank = site.getPermissions().rankLabel(site.getPermissions().rankIdOf(playerRef.getUuid()));
        commands.set("#LogRank.Text", PermissionService.isEnforced(site)
                ? "Seu cargo: " + rank + (site.getPermissions().hasOwner() ? " | Dono: " + site.getPermissions().getOwnerName() : "")
                : "Permissoes nao se aplicam a este assentamento.");

        commands.clear("#LogRows");
        List<ColonyEventEntry> entries = com.hycolonies.core.ui.ColonyUiData.pageOf(filtered, page, PAGE_SIZE);
        if (entries.isEmpty()) {
            commands.append("#LogRows", ROW_TEMPLATE_PATH);
            commands.set("#LogRows[0] #RowText.Text", "Nenhum evento registrado ainda.");
            return;
        }
        for (int i = 0; i < entries.size(); i++) {
            commands.append("#LogRows", ROW_TEMPLATE_PATH);
            com.hycolonies.core.ui.ColonyUiData.LogRow row = com.hycolonies.core.ui.ColonyUiData.logRow(entries.get(i));
            String sel = "#LogRows[" + i + "]";
            commands.set(sel + " #RowText.Text", row.title());
            commands.set(sel + " #RowTime.Text", row.timestamp());
            commands.set(sel + " #RowDetail.Text", row.detail());
            commands.set(sel + " #RowIcon.Background", com.hycolonies.core.ui.ColonyUiData.fromUiRoot(row.icon()));
        }
    }

    public static final class LogEventData {
        public static final BuilderCodec<LogEventData> CODEC = BuilderCodec.builder(
                        LogEventData.class,
                        LogEventData::new
                )
                .append(new KeyedCodec<>("Action", Codec.STRING), (d, v) -> d.action = v, d -> d.action)
                .add()
                .build();

        public String action;
    }
}
