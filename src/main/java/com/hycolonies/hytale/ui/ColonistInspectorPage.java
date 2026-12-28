package com.hycolonies.hytale.ui;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.colonist.ColonistProgression;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.colonist.ColonistSkill;
import com.hycolonies.core.colonist.SkillProgress;
import com.hycolonies.hytale.ColonistNameplateSync;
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

import java.util.Locale;
import java.util.Optional;

/**
 * Multi-tab Colonist Inspector UI (Geral / Skills / Trabalho) displaying all 11 skills,
 * XP progress bars, housing cap, and role multipliers.
 */
public class ColonistInspectorPage extends InteractiveCustomUIPage<ColonistInspectorPage.InspectorEventData> {

    public static final String LAYOUT_PATH = "Pages/HyColoniesColonistInspector.ui";

    private static final String TAB_GENERAL = "general";
    private static final String TAB_SKILLS = "skills";
    private static final String TAB_WORK = "work";

    private final HyColoniesPlugin plugin;
    private final World world;
    private final String colonyId;
    private final String colonistId;
    private String activeTab = TAB_SKILLS;

    public ColonistInspectorPage(
            PlayerRef playerRef,
            HyColoniesPlugin plugin,
            World world,
            String colonyId,
            String colonistId
    ) {
        super(playerRef, CustomPageLifetime.CanDismiss, InspectorEventData.CODEC);
        this.plugin = plugin;
        this.world = world;
        this.colonyId = colonyId;
        this.colonistId = colonistId;
    }

    @Override
    public void build(
            Ref<EntityStore> ref,
            UICommandBuilder commands,
            UIEventBuilder events,
            Store<EntityStore> store
    ) {
        commands.append(LAYOUT_PATH);
        bindStaticEvents(events);
        populate(commands);
    }

    @Override
    public void handleDataEvent(Ref<EntityStore> ref, Store<EntityStore> store, InspectorEventData data) {
        if (data == null || data.action == null) {
            return;
        }
        switch (data.action) {
            case "back" -> {
                Player player = store.getComponent(ref, Player.getComponentType());
                if (player != null) {
                    player.getPageManager().openCustomPage(
                            ref,
                            store,
                            new ColonistListPage(playerRef, plugin, world, colonyId)
                    );
                } else {
                    close();
                }
            }
            case "tab" -> {
                if (TAB_GENERAL.equals(data.target) || TAB_SKILLS.equals(data.target) || TAB_WORK.equals(data.target)) {
                    this.activeTab = data.target;
                }
                refresh();
            }
            case "tick1" -> {
                plugin.getCoordinator().advanceDays(1);
                plugin.saveRegistryQuietly();
                ColonistNameplateSync.syncAllWorldNameplates(world, plugin.getCoordinator().getRegistry());
                refresh();
            }
            default -> refresh();
        }
    }

    private void refresh() {
        UICommandBuilder commands = new UICommandBuilder();
        UIEventBuilder events = new UIEventBuilder();
        bindStaticEvents(events);
        populate(commands);
        sendUpdate(commands, events, false);
    }

    private void bindStaticEvents(UIEventBuilder events) {
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnBack",
                EventData.of("Action", "back"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#BtnTick1",
                EventData.of("Action", "tick1"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#TabGeneral",
                EventData.of("Action", "tab").append("Target", TAB_GENERAL), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#TabGeneralSelected",
                EventData.of("Action", "tab").append("Target", TAB_GENERAL), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#TabSkills",
                EventData.of("Action", "tab").append("Target", TAB_SKILLS), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#TabSkillsSelected",
                EventData.of("Action", "tab").append("Target", TAB_SKILLS), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#TabWork",
                EventData.of("Action", "tab").append("Target", TAB_WORK), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#TabWorkSelected",
                EventData.of("Action", "tab").append("Target", TAB_WORK), false);
    }

    private void populate(UICommandBuilder commands) {
        boolean isGeneral = TAB_GENERAL.equals(activeTab);
        boolean isSkills = TAB_SKILLS.equals(activeTab);
        boolean isWork = TAB_WORK.equals(activeTab);

        commands.set("#TabGeneralSelected.Visible", isGeneral);
        commands.set("#TabGeneral.Visible", !isGeneral);
        commands.set("#TabSkillsSelected.Visible", isSkills);
        commands.set("#TabSkills.Visible", !isSkills);
        commands.set("#TabWorkSelected.Visible", isWork);
        commands.set("#TabWork.Visible", !isWork);

        commands.set("#PanelGeneral.Visible", isGeneral);
        commands.set("#PanelSkills.Visible", isSkills);
        commands.set("#PanelWork.Visible", isWork);

        Optional<ColonySite> siteOpt = plugin.getCoordinator().getRegistry().findSite(colonyId);
        Optional<ColonistRecord> colonistOpt = siteOpt.flatMap(s -> s.findColonist(colonistId));
        if (siteOpt.isEmpty() || colonistOpt.isEmpty()) {
            commands.set("#InspectorTitle.Text", "Colono nao encontrado");
            commands.set("#InspectorSubtitle.Text", "ID: " + colonistId);
            return;
        }

        ColonySite site = siteOpt.get();
        ColonistRecord c = colonistOpt.get();
        ColonistProgression.RoleSkillPair pair = ColonistProgression.jobSkills(c.getRole());
        int cap = c.getSkillCap();

        // Header
        commands.set("#InspectorTitle.Text", c.getName());
        commands.set("#InspectorSubtitle.Text", String.format(
                Locale.US,
                "%s | %s | Nivel Geral: %d | Media 11 Skills: %.1f",
                ColonistRecord.roleDisplayName(c.getRole()),
                site.getName(),
                c.getOverallLevel(),
                c.getAverageSkillLevel()
        ));

        SkillProgress primaryProg = c.getSkill(pair.primary());
        double primaryNeeded = ColonistProgression.xpNeededForNext(primaryProg.getLevel());
        float primaryRatio = primaryProg.getLevel() >= cap
                ? 1.0f
                : (float) Math.max(0.0, Math.min(1.0, primaryProg.getXp() / primaryNeeded));
        commands.set("#HeaderXpBar.Value", primaryRatio);
        commands.set("#HeaderXpText.Text", primaryProg.getLevel() >= cap
                ? String.format(Locale.US, "Skill Principal (%s): Nv %d / %d (TETO)", pair.primary().displayName(), primaryProg.getLevel(), cap)
                : String.format(Locale.US, "Skill Principal (%s): Nv %d | %.1f / %.1f XP", pair.primary().displayName(), primaryProg.getLevel(), primaryProg.getXp(), primaryNeeded));

        // Tab: Geral
        commands.set("#GenIdentityLine1.Text", String.format(
                Locale.US,
                "ID: %s | Origem: %s",
                c.getId(),
                c.isNativeResident() ? "Residente Nativo" : "Colono Assentado"
        ));
        commands.set("#GenIdentityLine2.Text", String.format(
                Locale.US,
                "Colonia: %s (%s) | Funcao: %s",
                site.getName(),
                site.getSpecialization().name(),
                ColonistRecord.roleDisplayName(c.getRole())
        ));
        commands.set("#GenLevelsLine1.Text", String.format(
                Locale.US,
                "Nivel Geral: %d | Media das 11 Skills: %.2f | Inteligencia: Nv %d",
                c.getOverallLevel(),
                c.getAverageSkillLevel(),
                c.getSkillLevel(ColonistSkill.INTELLIGENCE)
        ));
        commands.set("#GenLevelsLine2.Text", String.format(
                Locale.US,
                "Moradia Nv %d -> Teto de Skill: Nv %d | Predio de Trabalho: Nv %d",
                c.getHousingLevel(),
                cap,
                c.getWorkBuildingLevel()
        ));
        commands.set("#GenNeedsLine1.Text", String.format(
                Locale.US,
                "Saciedade: %.1f / 20.0 (%s)",
                c.getSaturation(),
                c.getSaturation() > 0.0 ? "Ganhando XP" : "FAMINTO — sem ganho de XP"
        ));
        commands.set("#GenNeedsLine2.Text", String.format(
                Locale.US,
                "Felicidade: %.1f / 10.0 | Dia atual da colonia: %d",
                c.getHappiness(),
                plugin.getCoordinator().getRegistry().getCurrentDay()
        ));
        boolean isLive = c.getNpcUuid() != null && !c.getNpcUuid().isBlank();
        commands.set("#GenWorldLine1.Text", String.format(
                Locale.US,
                "Chegou no Dia %d | NPC: %s",
                c.getBornDay(),
                isLive ? "Ativo no mundo (" + c.getNpcUuid().substring(0, Math.min(8, c.getNpcUuid().length())) + ")" : "Em simulacao (fora de alcance)"
        ));

        // Tab: Skills (11 rows)
        ColonistSkill[] allSkills = ColonistSkill.values();
        for (int i = 0; i < allSkills.length; i++) {
            ColonistSkill skill = allSkills[i];
            SkillProgress prog = c.getSkill(skill);
            double needed = ColonistProgression.xpNeededForNext(prog.getLevel());
            boolean atCap = prog.getLevel() >= cap;
            float ratio = atCap ? 1.0f : (float) Math.max(0.0, Math.min(1.0, prog.getXp() / needed));

            String badge = roleBadgeFor(skill, pair);
            commands.set("#SkillName" + i + ".Text", badge.isEmpty() ? skill.displayName() : skill.displayName() + " " + badge);
            commands.set("#SkillLevel" + i + ".Text", String.format(Locale.US, "Nv %d/%d", prog.getLevel(), cap));
            commands.set("#SkillBar" + i + ".Value", ratio);
            commands.set("#SkillXp" + i + ".Text", atCap
                    ? "TETO"
                    : String.format(Locale.US, "%.0f / %.0f XP", prog.getXp(), needed));
        }

        // Tab: Trabalho
        commands.set("#WorkRoleLine1.Text", String.format(
                Locale.US,
                "Funcao: %s (%s) | Nivel do Predio: %d",
                ColonistRecord.roleDisplayName(c.getRole()),
                c.getRole().name(),
                c.getWorkBuildingLevel()
        ));
        commands.set("#WorkRoleLine2.Text", String.format(
                Locale.US,
                "Nameplate no NPC: %s",
                c.formatNameplate()
        ));

        ColonistSkill pSkill = pair.primary();
        commands.set("#WorkPrimaryLine1.Text", String.format(
                Locale.US,
                "%s — Nv %d / %d",
                pSkill.displayName(), c.getSkillLevel(pSkill), cap
        ));
        commands.set("#WorkPrimaryLine2.Text", String.format(
                Locale.US,
                "Complementar (+10%%): %s | Adversa (-10%%): %s",
                pSkill.complementary() != null ? pSkill.complementary().displayName() : "Nenhuma",
                pSkill.adverse() != null ? pSkill.adverse().displayName() : "Nenhuma"
        ));

        ColonistSkill sSkill = pair.secondary();
        commands.set("#WorkSecondaryLine1.Text", String.format(
                Locale.US,
                "%s — Nv %d / %d",
                sSkill.displayName(), c.getSkillLevel(sSkill), cap
        ));
        commands.set("#WorkSecondaryLine2.Text", String.format(
                Locale.US,
                "Complementar (+5%%): %s | Adversa (-5%%): %s",
                sSkill.complementary() != null ? sSkill.complementary().displayName() : "Nenhuma",
                sSkill.adverse() != null ? sSkill.adverse().displayName() : "Nenhuma"
        ));

        int bldBonusPct = (c.getWorkBuildingLevel() + c.getHousingLevel()) * 10;
        int intBonusPct = c.getSkillLevel(ColonistSkill.INTELLIGENCE);
        commands.set("#WorkMultLine1.Text", String.format(
                Locale.US,
                "Bonus de Predios (Trabalho + Moradia): +%d%% XP",
                bldBonusPct
        ));
        commands.set("#WorkMultLine2.Text", String.format(
                Locale.US,
                "Bonus de Inteligencia (Nv %d): +%d%% XP | Teto atual: Nv %d",
                intBonusPct, intBonusPct, cap
        ));
    }

    private static String roleBadgeFor(ColonistSkill skill, ColonistProgression.RoleSkillPair pair) {
        if (skill == pair.primary()) {
            return "[PRIM]";
        }
        if (skill == pair.secondary()) {
            return "[SEC]";
        }
        if (skill == pair.primary().complementary() || skill == pair.secondary().complementary()) {
            return "[+]";
        }
        if (skill == pair.primary().adverse() || skill == pair.secondary().adverse()) {
            return "[-]";
        }
        return "";
    }

    public static final class InspectorEventData {
        public static final BuilderCodec<InspectorEventData> CODEC = BuilderCodec.builder(
                        InspectorEventData.class,
                        InspectorEventData::new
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
