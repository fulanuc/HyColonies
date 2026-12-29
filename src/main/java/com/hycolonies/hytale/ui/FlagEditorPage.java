package com.hycolonies.hytale.ui;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.flag.ColonyColor;
import com.hycolonies.core.flag.ColonyFlag;
import com.hycolonies.core.flag.EmblemPattern;
import com.hycolonies.core.flag.FlagAssets;
import com.hycolonies.core.flag.FlagService;
import com.hycolonies.core.permission.PermissionService;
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

/**
 * "Bandeira da Colonia" editor: emblem pattern (16 masks), colony colour, emblem primary and
 * secondary colours, with a swatch + mask preview (no PNG per combination). Saving requires the
 * owner or an officer ({@link FlagService#denyManage}) and goes through FlagService, which writes
 * the event log; banners in the world are refreshed afterwards.
 */
public class FlagEditorPage extends InteractiveCustomUIPage<FlagEditorPage.FlagEventData> {

    public static final String LAYOUT_PATH = "Pages/HyColoniesFlagEditor.ui";

    private final HyColoniesPlugin plugin;
    private final World world;
    private final String colonyId;

    private EmblemPattern pattern;
    private ColonyColor color;
    private ColonyColor primary;
    private ColonyColor secondary;
    private boolean loaded = false;
    private String status = "";

    public FlagEditorPage(PlayerRef playerRef, HyColoniesPlugin plugin, World world, String colonyId) {
        super(playerRef, CustomPageLifetime.CanDismiss, FlagEventData.CODEC);
        this.plugin = plugin;
        this.world = world;
        this.colonyId = colonyId;
    }

    private Optional<ColonySite> site() {
        return plugin.getCoordinator().getRegistry().findSite(colonyId);
    }

    private void loadFrom(ColonySite site) {
        ColonyFlag f = FlagService.flagOf(site);
        pattern = f.getPattern();
        color = f.getColor();
        primary = f.getPrimary();
        secondary = f.getSecondary();
        loaded = true;
    }

    private PermissionService.Actor actor() {
        return PermissionService.Actor.player(playerRef.getUuid(), playerRef.getUsername());
    }

    @Override
    public void build(Ref<EntityStore> ref, UICommandBuilder commands, UIEventBuilder events, Store<EntityStore> store) {
        commands.append(LAYOUT_PATH);
        populate(commands, events);
    }

    @Override
    public void handleDataEvent(Ref<EntityStore> ref, Store<EntityStore> store, FlagEventData data) {
        if (data == null || data.action == null) {
            return;
        }
        if (ColonyTabs.isTabAction(data.action)) {
            ColonyTabs.open(data.action, playerRef, plugin, world, colonyId, ref, store);
            return;
        }
        Optional<ColonySite> opt = site();
        if (opt.isEmpty()) {
            close();
            return;
        }
        ColonySite site = opt.get();
        if (!loaded) {
            loadFrom(site);
        }
        String a = data.action;
        int idx = parseIndex(data.target);
        if (a.equals("pattern") && idx >= 0 && idx < EmblemPattern.values().length) {
            pattern = EmblemPattern.values()[idx];
        } else if (a.equals("color") && idx >= 0 && idx < ColonyColor.values().length) {
            color = ColonyColor.values()[idx];
        } else if (a.equals("primary") && idx >= 0 && idx < ColonyColor.values().length) {
            primary = ColonyColor.values()[idx];
        } else if (a.equals("secondary") && idx >= 0 && idx < ColonyColor.values().length) {
            secondary = ColonyColor.values()[idx];
        } else if (a.equals("restore")) {
            loadFrom(site);
            status = "Selecao restaurada para a bandeira atual.";
        } else if (a.equals("save")) {
            save(site);
        } else if (a.equals("back")) {
            Player player = store.getComponent(ref, Player.getComponentType());
            if (player != null) {
                player.getPageManager().openCustomPage(ref, store, new HyColoniesOverviewPage(playerRef, plugin, world));
            } else {
                close();
            }
            return;
        }
        refresh();
    }

    private void save(ColonySite site) {
        Optional<String> denied = FlagService.denyManage(site, actor());
        if (denied.isPresent()) {
            status = denied.get();
            return;
        }
        ColonyFlag before = FlagService.flagOf(site).copy();
        long day = plugin.getCoordinator().getRegistry().getCurrentDay();
        StringBuilder msg = new StringBuilder();
        if (before.getColor() != color) {
            FlagService.Result r = FlagService.setColor(site, color.id(), actor(), day);
            msg.append(r.message()).append(' ');
        }
        if (before.getPattern() != pattern || before.getPrimary() != primary || before.getSecondary() != secondary) {
            FlagService.Result r = FlagService.setEmblem(site, pattern.id(), primary.id(), secondary.id(), actor(), day);
            msg.append(r.message());
        }
        if (msg.length() == 0) {
            status = "Nada mudou na bandeira.";
            return;
        }
        plugin.saveRegistryQuietly();
        refreshBanners();
        status = msg.toString().trim();
    }

    private void refreshBanners() {
        try {
            var banners = com.hycolonies.hytale.map.ColonyIdentityRuntime.banners();
            if (banners == null || world == null) {
                return;
            }
            if (world.isInThread()) {
                banners.updateAll(world);
            } else {
                world.execute(() -> banners.updateAll(world));
            }
        } catch (RuntimeException ignored) {
            // banners refresh on the next poll anyway
        }
    }

    private static int parseIndex(String s) {
        try {
            return s == null ? -1 : Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void refresh() {
        UICommandBuilder commands = new UICommandBuilder();
        UIEventBuilder events = new UIEventBuilder();
        populate(commands, events);
        sendUpdate(commands, events, false);
    }

    private static String button(String id, int w, int h, String bg, boolean selected) {
        return "Button #" + id + " { Anchor: (Width: " + w + ", Height: " + h + "); Style: (Default: (Background: "
                + bg + "), Hovered: (Background: #ffffff(0.85)), Pressed: (Background: #ffffff)); } ";
    }

    private void populate(UICommandBuilder commands, UIEventBuilder events) {
        ColonyTabs.attach(commands, events, "#FlagTabs", ColonyTabs.Tab.FLAG);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnBack", EventData.of("Action", "back"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnRestore", EventData.of("Action", "restore"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnSaveFlag", EventData.of("Action", "save"), false);
        commands.clear("#PatternGrid");
        commands.clear("#ColorRow");
        commands.clear("#PrimaryRow");
        commands.clear("#SecondaryRow");
        Optional<ColonySite> opt = site();
        if (opt.isEmpty()) {
            commands.set("#FlagTitle.Text", "Colonia nao encontrada");
            return;
        }
        ColonySite site = opt.get();
        if (!loaded) {
            loadFrom(site);
        }
        commands.set("#FlagTitle.Text", "Bandeira da Colonia - " + site.getName());

        // Patterns: 2 rows x 8, each a swatch of the primary colour with the untinted mask on top.
        StringBuilder sb = new StringBuilder();
        EmblemPattern[] patterns = EmblemPattern.values();
        for (int row = 0; row < 2; row++) {
            sb.append("Group { Anchor: (Height: 82); LayoutMode: Left; ");
            for (int col = 0; col < 8; col++) {
                int i = row * 8 + col;
                if (i >= patterns.length) {
                    break;
                }
                EmblemPattern p = patterns[i];
                boolean sel = p == pattern;
                sb.append("Group { Anchor: (Width: 72, Height: 80); LayoutMode: Top; ");
                String mask = ColonyUiData.emblemMaskFromPages(p);
                sb.append("Button #Pat").append(i).append(" { Anchor: (Width: 64, Height: 60); Background: ")
                        .append(primary.hex()).append("; Style: (Default: (Background: ").append(mask)
                        .append("), Hovered: (Background: ").append(mask)
                        .append("), Pressed: (Background: ").append(mask).append(")); } ");
                sb.append("Label #PatName").append(i).append(" { Text: \"").append(sel ? "> " : "").append(p.getDisplayName())
                        .append("\"; Style: (FontSize: 10, TextColor: ").append(sel ? "#f5d07a" : "#c4d1e0")
                        .append(", HorizontalAlignment: Center); Anchor: (Width: 70, Height: 16); } } ");
                sb.append("Group { Anchor: (Width: 3); } ");
            }
            sb.append("} ");
        }
        commands.appendInline("#PatternGrid", sb.toString());
        for (int i = 0; i < patterns.length; i++) {
            events.addEventBinding(CustomUIEventBindingType.Activating, "#Pat" + i,
                    EventData.of("Action", "pattern").append("Target", String.valueOf(i)), false);
        }

        colorRow(commands, events, "#ColorRow", "Col", "color", color);
        colorRow(commands, events, "#PrimaryRow", "Pri", "primary", primary);
        colorRow(commands, events, "#SecondaryRow", "Sec", "secondary", secondary);

        // Preview: colony colour cloth, primary disc, secondary-independent mask.
        commands.set("#PreviewCloth.Background", color.hex());
        commands.set("#PreviewPrimary.Background", primary.hex());
        commands.set("#PreviewMask.Background", ColonyUiData.emblemMaskFromPages(pattern));
        commands.set("#PreviewPattern.Text", pattern.getDisplayName());
        commands.set("#PreviewColors.Text", "Cor da colonia: " + color.getDisplayName() + " | Emblema: "
                + primary.getDisplayName() + " / " + secondary.getDisplayName());
        ColonyFlag draft = new ColonyFlag(color, pattern, primary, secondary);
        commands.set("#PreviewBanner.Text", "Estandarte: " + FlagAssets.bannerStateBlockId(draft)
                + " (textura " + FlagAssets.bannerTexturePath(draft) + ")");

        Optional<String> denied = FlagService.denyManage(site, actor());
        commands.set("#FlagPermission.Text", denied.isPresent() ? denied.get()
                : "Voce pode salvar a bandeira. A cor secundaria aparece no emblema do estandarte quando o pacote dinamico entrar.");
        commands.set("#BtnSaveFlag.Visible", denied.isEmpty());
        commands.set("#FlagStatus.Text", status);
    }

    private void colorRow(UICommandBuilder commands, UIEventBuilder events, String container, String prefix,
                          String action, ColonyColor selected) {
        StringBuilder sb = new StringBuilder();
        ColonyColor[] colors = ColonyColor.values();
        for (int i = 0; i < colors.length; i++) {
            sb.append(button(prefix + i, 32, 32, colors[i].hex(), colors[i] == selected));
            sb.append("Group { Anchor: (Width: 5); } ");
        }
        commands.appendInline(container, sb.toString());
        for (int i = 0; i < colors.length; i++) {
            events.addEventBinding(CustomUIEventBindingType.Activating, "#" + prefix + i,
                    EventData.of("Action", action).append("Target", String.valueOf(i)), false);
        }
    }

    public static final class FlagEventData {
        public static final BuilderCodec<FlagEventData> CODEC = BuilderCodec.builder(
                        FlagEventData.class, FlagEventData::new)
                .append(new KeyedCodec<>("Action", Codec.STRING), (d, v) -> d.action = v, d -> d.action).add()
                .append(new KeyedCodec<>("Target", Codec.STRING), (d, v) -> d.target = v, d -> d.target).add()
                .build();

        public String action;
        public String target;
    }
}
