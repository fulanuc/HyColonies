package com.hycolonies.hytale.ui;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.colonist.ColonistFactory;
import com.hycolonies.core.colonist.ColonistProgression;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.hytale.ColonistNameplateSync;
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

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Dynamic colonist roster UI for a single {@link ColonySite}, built using repeated
 * {@code HyColoniesColonistRow.ui} templates and indexed selectors.
 */
public class ColonistListPage extends InteractiveCustomUIPage<ColonistListPage.ListEventData> {

    public static final String LAYOUT_PATH = "Pages/HyColoniesColonistList.ui";
    public static final String ROW_TEMPLATE_PATH = "Pages/HyColoniesColonistRow.ui";

    private final HyColoniesPlugin plugin;
    private final World world;
    private final String colonyId;

    public ColonistListPage(PlayerRef playerRef, HyColoniesPlugin plugin, World world, String colonyId) {
        super(playerRef, CustomPageLifetime.CanDismiss, ListEventData.CODEC);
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
    public void handleDataEvent(Ref<EntityStore> ref, Store<EntityStore> store, ListEventData data) {
        if (data == null || data.action == null) {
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
            }
            case "tick1" -> {
                plugin.getCoordinator().advanceDays(1);
                plugin.saveRegistryQuietly();
                ColonistNameplateSync.syncAllWorldNameplates(world, plugin.getCoordinator().getRegistry());
                refresh();
            }
            case "tick5" -> {
                plugin.getCoordinator().advanceDays(5);
                plugin.saveRegistryQuietly();
                ColonistNameplateSync.syncAllWorldNameplates(world, plugin.getCoordinator().getRegistry());
                refresh();
            }
            case "refresh" -> refresh();
            case "inspect" -> {
                if (data.target != null && !data.target.isBlank()) {
                    Player player = store.getComponent(ref, Player.getComponentType());
                    if (player != null) {
                        player.getPageManager().openCustomPage(
                                ref,
                                store,
                                new ColonistInspectorPage(playerRef, plugin, world, colonyId, data.target)
                        );
                    }
                }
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
        Optional<ColonySite> siteOpt = plugin.getCoordinator().getRegistry().findSite(colonyId);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnBack",
                EventData.of("Action", "back"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnTick1",
                EventData.of("Action", "tick1"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnTick5",
                EventData.of("Action", "tick5"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnRefresh",
                EventData.of("Action", "refresh"), false);

        commands.clear("#ColonistRows");

        if (siteOpt.isEmpty()) {
            commands.set("#ListTitle.Text", "Colônia não encontrada");
            commands.set("#ListSummary.Text", "ID: " + colonyId);
            commands.set("#EmptyLabel.Visible", true);
            return;
        }

        ColonySite site = siteOpt.get();
        long day = plugin.getCoordinator().getRegistry().getCurrentDay();
        int stageHousing = ColonistFactory.stageHousingLevel(site.getStage());
        int cap = ColonistProgression.skillCapForHousingLevel(stageHousing);
        List<ColonistRecord> roster = site.getColonists();

        commands.set("#ListTitle.Text", "Colonos — " + site.getName());
        commands.set("#ListSummary.Text", String.format(
                Locale.US,
                "Dia %d | Estágio: %s | Colonos: %s | Teto de Skill: Nv %d",
                day, site.getStage().name(), roster.size() + "/" + com.hycolonies.core.housing.PopulationCap.of(site), cap
        ));

        if (roster.isEmpty()) {
            commands.set("#EmptyLabel.Visible", true);
            return;
        }

        commands.set("#EmptyLabel.Visible", false);
        for (int i = 0; i < roster.size(); i++) {
            ColonistRecord c = roster.get(i);
            commands.append("#ColonistRows", ROW_TEMPLATE_PATH);
            String rowPrefix = "#ColonistRows[" + i + "]";

            String originLabel = c.isNativeResident() ? "Nativo" : "Colono";
            commands.set(rowPrefix + " #RowNameRole.Text", String.format(
                    Locale.US,
                    "%s — %s (%s)",
                    c.getName(),
                    ColonistRecord.roleDisplayName(c.getRole()),
                    originLabel
            ));
            String liveTag = (c.getNpcUuid() != null && !c.getNpcUuid().isBlank()) ? "No mundo" : "Simulado";
            commands.set(rowPrefix + " #RowStats.Text", String.format(
                    Locale.US,
                    "Nv %d | Media: %.1f | Fel: %.1f/10 | Sac: %.0f/20 | %s",
                    c.getOverallLevel(),
                    c.getAverageSkillLevel(),
                    c.getHappiness(),
                    c.getSaturation(),
                    liveTag
            ));
            int health = com.hycolonies.core.ui.ColonyUiData.healthPct(c);
            int mood = com.hycolonies.core.ui.ColonyUiData.moodPct(c);
            commands.set(rowPrefix + " #HealthBar.Value", (float) (health / 100.0));
            commands.set(rowPrefix + " #HealthText.Text", health + "%");
            commands.set(rowPrefix + " #MoodBar.Value", (float) (mood / 100.0));
            commands.set(rowPrefix + " #MoodText.Text", mood + "%");
            events.addEventBinding(
                    CustomUIEventBindingType.Activating,
                    rowPrefix + " #BtnInspect",
                    EventData.of("Action", "inspect").append("Target", c.getId()),
                    false
            );
        }
    }

    public static final class ListEventData {
        public static final BuilderCodec<ListEventData> CODEC = BuilderCodec.builder(
                        ListEventData.class,
                        ListEventData::new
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
