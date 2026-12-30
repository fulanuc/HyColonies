package com.hycolonies.hytale.ui;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.flag.ColonyFlag;
import com.hycolonies.core.map.ColonyMapSnapshot;
import com.hycolonies.hytale.HyColoniesPlugin;
import com.hycolonies.hytale.map.ColonyWorldMapMarkerProvider;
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
 * Town Hall "Planta da cidade": top-down plan of the colony with building footprints (reserved final
 * area; unbuilt areas are dimmed), colonist positions, the colony flag and a legend. Clicking a
 * building cell (or its entry in the side list) opens {@link BuildingInspectorPage}.
 */
public class ColonyMapPage extends InteractiveCustomUIPage<ColonyMapPage.PlanEventData> {

    public static final String LAYOUT_PATH = "Pages/HyColoniesCityPlan.ui";
    public static final String LEGEND_ROW_PATH = "Pages/HyColoniesCityPlanLegendRow.ui";
    public static final String LIST_ROW_PATH = "Pages/HyColoniesCityPlanListRow.ui";

    private static final int CANVAS_W = 672;
    private static final int CANVAS_H = 528;
    private static final int MAX_CELLS = 48;

    private final HyColoniesPlugin plugin;
    private final World world;
    private final String colonyId;
    private String status = "Clique em um prédio na planta para gerenciar.";

    public ColonyMapPage(PlayerRef playerRef, HyColoniesPlugin plugin, World world, String colonyId) {
        super(playerRef, CustomPageLifetime.CanDismiss, PlanEventData.CODEC);
        this.plugin = plugin;
        this.world = world;
        this.colonyId = colonyId;
    }

    /** Path of the pre-tinted emblem PNG relative to the page folder, or null if it is not packaged. */
    private static String emblemResource(ColonyFlag flag) {
        String rel = com.hycolonies.core.flag.FlagAssets.uiEmblemPath(flag);
        try (java.io.InputStream in = ColonyMapPage.class.getClassLoader()
                .getResourceAsStream("Common/UI/Custom/Pages/" + rel)) {
            return in != null ? "Pages/" + rel : null;
        } catch (java.io.IOException e) {
            return null;
        }
    }

    private Optional<ColonySite> site() {
        return plugin.getCoordinator().getRegistry().findSite(colonyId);
    }

    private ColonyMapSnapshot snapshot(ColonySite site) {
        ColonyWorldMapMarkerProvider p = ColonyWorldMapMarkerProvider.get();
        return p != null ? p.snapshot(site) : ColonyMapSnapshot.of(site, null);
    }

    @Override
    public void build(Ref<EntityStore> ref, UICommandBuilder commands, UIEventBuilder events, Store<EntityStore> store) {
        commands.append(LAYOUT_PATH);
        populate(commands, events);
    }

    private void populate(UICommandBuilder commands, UIEventBuilder events) {
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnBack", EventData.of("Action", "close"));
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnRefresh", EventData.of("Action", "refresh"));
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnBuildings", EventData.of("Action", "buildings"));
        Optional<ColonySite> opt = site();
        commands.clear("#PlanCanvas");
        commands.clear("#LegendRows");
        commands.clear("#PlanBuildingList");
        if (opt.isEmpty()) {
            commands.set("#PlanTitle.Text", "Colônia não encontrada");
            return;
        }
        ColonySite site = opt.get();
        ColonyMapSnapshot snap = snapshot(site);
        ColonyFlag flag = snap.getFlag();
        commands.set("#PlanTitle.Text", "Planta da Cidade - " + site.getName());
        commands.set("#PlanSummary.Text", "Prédios: " + snap.getBuildings().size() + " | Colonos: "
                + snap.getColonists().size() + "/" + com.hycolonies.core.housing.PopulationCap.of(site) + " | Centro: " + site.getX() + ", " + site.getZ() + " | Norte = topo");
        commands.set("#PlanStatus.Text", status);
        // Lean fallback: colony-colour swatch plus the untinted pattern mask. No PNG per combination.
        commands.set("#FlagSwatch.Background", flag.getPrimary().hex());
        String emblem = emblemResource(flag);
        if (emblem != null) {
            commands.set("#FlagMask.Background", emblem);
        }
        commands.set("#FlagTitle.Text", "Bandeira: " + flag.getColor().getDisplayName());
        commands.set("#FlagDetails.Text", flag.getPattern().getDisplayName() + " | "
                + flag.getPrimary().getDisplayName() + " / " + flag.getSecondary().getDisplayName());

        int minX = snap.getAreaMinX();
        int maxX = snap.getAreaMaxX();
        int minZ = snap.getAreaMinZ();
        int maxZ = snap.getAreaMaxZ();
        for (ColonyMapSnapshot.ColonistView c : snap.getColonists()) {
            minX = Math.min(minX, (int) Math.floor(c.x()) - 2);
            maxX = Math.max(maxX, (int) Math.floor(c.x()) + 2);
            minZ = Math.min(minZ, (int) Math.floor(c.z()) - 2);
            maxZ = Math.max(maxZ, (int) Math.floor(c.z()) + 2);
        }
        int spanX = maxX - minX + 1;
        int spanZ = maxZ - minZ + 1;
        int scale = 1;
        while (Math.ceil((double) spanX / scale) > MAX_CELLS || Math.ceil((double) spanZ / scale) > MAX_CELLS) {
            scale++;
        }
        int cols = (int) Math.ceil((double) spanX / scale);
        int rows = (int) Math.ceil((double) spanZ / scale);
        int cell = Math.max(4, Math.min(CANVAS_W / Math.max(1, cols), CANVAS_H / Math.max(1, rows)));
        int padLeft = Math.max(0, (CANVAS_W - cell * cols) / 2);
        int padTop = Math.max(0, (CANVAS_H - cell * rows) / 2);

        String[][] owner = new String[rows][cols];
        String[][] color = new String[rows][cols];
        boolean[][] built = new boolean[rows][cols];
        for (ColonyMapSnapshot.BuildingView b : snap.getBuildings()) {
            for (int wz = b.minZ(); wz <= b.maxZ(); wz++) {
                for (int wx = b.minX(); wx <= b.maxX(); wx++) {
                    int c = (wx - minX) / scale;
                    int r = (wz - minZ) / scale;
                    if (r >= 0 && r < rows && c >= 0 && c < cols) {
                        owner[r][c] = b.id();
                        color[r][c] = ColonyMapSnapshot.uiColorFor(b.type());
                        built[r][c] = b.built();
                    }
                }
            }
        }
        String[][] marker = new String[rows][cols];
        for (ColonyMapSnapshot.BuildingView b : snap.getBuildings()) {
            int c = (b.centerX() - minX) / scale;
            int r = (b.centerZ() - minZ) / scale;
            if (r >= 0 && r < rows && c >= 0 && c < cols && b.id().equals(owner[r][c])) {
                marker[r][c] = com.hycolonies.core.ui.ColonyUiData.fromPages(
                        com.hycolonies.core.ui.ColonyUiData.planMarker(b.type()));
            }
        }
        boolean[][] colonist = new boolean[rows][cols];
        for (ColonyMapSnapshot.ColonistView cv : snap.getColonists()) {
            int c = ((int) Math.floor(cv.x()) - minX) / scale;
            int r = ((int) Math.floor(cv.z()) - minZ) / scale;
            if (r >= 0 && r < rows && c >= 0 && c < cols) {
                colonist[r][c] = true;
            }
        }

        StringBuilder sb = new StringBuilder();
        if (padTop > 0) {
            sb.append("Group { Anchor: (Height: ").append(padTop).append("); }\n");
        }
        int cellIndex = 0;
        for (int r = 0; r < rows; r++) {
            sb.append("Group { Anchor: (Height: ").append(cell).append("); LayoutMode: Left; ");
            if (padLeft > 0) {
                sb.append("Group { Anchor: (Width: ").append(padLeft).append("); } ");
            }
            for (int c = 0; c < cols; c++) {
                String bg;
                if (owner[r][c] != null) {
                    bg = built[r][c] ? color[r][c] : dim(color[r][c]);
                } else {
                    int wx = minX + c * scale;
                    int wz = minZ + r * scale;
                    boolean border = wx <= snap.getAreaMinX() + scale - 1 || wx + scale - 1 >= snap.getAreaMaxX()
                            || wz <= snap.getAreaMinZ() + scale - 1 || wz + scale - 1 >= snap.getAreaMaxZ();
                    boolean inside = wx >= snap.getAreaMinX() && wx <= snap.getAreaMaxX()
                            && wz >= snap.getAreaMinZ() && wz <= snap.getAreaMaxZ();
                    bg = border && inside ? flag.getColor().hex() + "(0.55)" : "#243522";
                }
                if (owner[r][c] != null) {
                    sb.append("Button #Cell").append(cellIndex).append(" { Anchor: (Width: ").append(cell)
                            .append(", Height: ").append(cell).append("); Style: (Default: (Background: ")
                            .append(marker[r][c] != null && cell >= 10 ? marker[r][c] : bg)
                            .append("), Hovered: (Background: #ffffff(0.85)), Pressed: (Background: #ffffff)); } ");
                } else {
                    sb.append("Group { Anchor: (Width: ").append(cell).append(", Height: ").append(cell)
                            .append("); Background: ").append(bg).append(";");
                    if (colonist[r][c]) {
                        int dot = Math.max(3, cell / 2);
                        int off = (cell - dot) / 2;
                        sb.append(" Group { Anchor: (Left: ").append(off).append(", Top: ").append(off)
                                .append(", Width: ").append(dot).append(", Height: ").append(dot)
                                .append("); Background: #ffffff; }");
                    }
                    sb.append(" } ");
                }
                cellIndex++;
            }
            sb.append("}\n");
        }
        commands.appendInline("#PlanCanvas", sb.toString());

        cellIndex = 0;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (owner[r][c] != null) {
                    events.addEventBinding(CustomUIEventBindingType.Activating, "#Cell" + cellIndex,
                            EventData.of("Action", "inspect").append("BuildingId", owner[r][c]));
                }
                cellIndex++;
            }
        }

        int li = 0;
        for (BuildingType t : BuildingType.values()) {
            legend(commands, li++, ColonyMapSnapshot.uiColorFor(t), ColonyMapSnapshot.symbolFor(t) + " " + t.getDisplayName());
        }
        legend(commands, li++, "#6b7a66", "Área reservada ainda não construida (tom escuro)");
        legend(commands, li++, "#ffffff", "Colono (posição atual ou local de trabalho)");
        legend(commands, li, flag.getColor().hex(), "Limite da área da colônia (cor da bandeira)");

        int bi = 0;
        for (ColonyMapSnapshot.BuildingView b : snap.getBuildings()) {
            commands.append("#PlanBuildingList", LIST_ROW_PATH);
            String sel = "#PlanBuildingList[" + bi + "]";
            commands.set(sel + " #BtnPlanInspect.Text", b.index() + ". " + b.name() + " Nv " + b.level());
            events.addEventBinding(CustomUIEventBindingType.Activating, sel + " #BtnPlanInspect",
                    EventData.of("Action", "inspect").append("BuildingId", b.id()));
            bi++;
        }
    }

    private static void legend(UICommandBuilder commands, int index, String color, String text) {
        commands.append("#LegendRows", LEGEND_ROW_PATH);
        String sel = "#LegendRows[" + index + "]";
        commands.set(sel + " #LegendSwatch.Background", color);
        commands.set(sel + " #LegendText.Text", text);
    }

    /** Darker version of a #RRGGBB colour for reserved, unbuilt footprints. */
    static String dim(String hex) {
        try {
            int rgb = Integer.parseInt(hex.substring(1), 16);
            int r = (int) (((rgb >> 16) & 0xFF) * 0.45);
            int g = (int) (((rgb >> 8) & 0xFF) * 0.45);
            int b = (int) ((rgb & 0xFF) * 0.45);
            return String.format("#%02x%02x%02x", r, g, b);
        } catch (RuntimeException e) {
            return "#444444";
        }
    }

    @Override
    public void handleDataEvent(Ref<EntityStore> ref, Store<EntityStore> store, PlanEventData data) {
        if (data == null || data.action == null) {
            return;
        }
        Player player = store.getComponent(ref, Player.getComponentType());
        switch (data.action) {
            case "close" -> close();
            case "refresh" -> {
                UICommandBuilder commands = new UICommandBuilder();
                UIEventBuilder events = new UIEventBuilder();
                populate(commands, events);
                sendUpdate(commands, events, true);
            }
            case "buildings" -> {
                if (player != null) {
                    player.getPageManager().openCustomPage(ref, store, new BuildingListPage(playerRef, plugin, world, colonyId));
                }
            }
            case "inspect" -> {
                if (player != null && data.buildingId != null) {
                    player.getPageManager().openCustomPage(ref, store,
                            new BuildingInspectorPage(playerRef, plugin, world, colonyId, data.buildingId));
                }
            }
            default -> {
            }
        }
    }

    public static final class PlanEventData {
        public static final BuilderCodec<PlanEventData> CODEC = BuilderCodec.builder(
                        PlanEventData.class,
                        PlanEventData::new
                )
                .append(new KeyedCodec<>("Action", Codec.STRING), (d, v) -> d.action = v, d -> d.action).add()
                .append(new KeyedCodec<>("BuildingId", Codec.STRING), (d, v) -> d.buildingId = v, d -> d.buildingId).add()
                .build();

        public String action;
        public String buildingId;
    }
}
