package com.hycolonies;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.eventlog.ColonyEventCategory;
import com.hycolonies.core.flag.ColonyColor;
import com.hycolonies.core.flag.EmblemPattern;
import com.hycolonies.core.flag.FlagAssets;
import com.hycolonies.core.flag.LegacyBannerStates;
import com.hycolonies.core.ui.ColonyUiData;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** Data feeding the Direction B screens, UI asset references, and the flag leftovers. */
class DirectionBUiDataTest {

    private static String res(String path) throws Exception {
        try (InputStream in = DirectionBUiDataTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in, "missing resource " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static boolean exists(String path) {
        try (InputStream in = DirectionBUiDataTest.class.getClassLoader().getResourceAsStream(path)) {
            return in != null;
        } catch (Exception e) {
            return false;
        }
    }

    @Tag("fast")
    @Test
    void logCategoriesMapToChips() {
        assertEquals(ColonyUiData.LogFilter.BUILD, ColonyUiData.filterOf(ColonyEventCategory.BUILDING));
        assertEquals(ColonyUiData.LogFilter.BUILD, ColonyUiData.filterOf(ColonyEventCategory.GROWTH));
        assertEquals(ColonyUiData.LogFilter.COLONIST, ColonyUiData.filterOf(ColonyEventCategory.COLONIST));
        assertEquals(ColonyUiData.LogFilter.COLONIST, ColonyUiData.filterOf(ColonyEventCategory.GATHERING));
        assertEquals(ColonyUiData.LogFilter.RESOURCE, ColonyUiData.filterOf(ColonyEventCategory.WAREHOUSE));
        assertEquals(ColonyUiData.LogFilter.RESOURCE, ColonyUiData.filterOf(ColonyEventCategory.REQUEST));
        assertEquals(ColonyUiData.LogFilter.RESOURCE, ColonyUiData.filterOf(ColonyEventCategory.TRADE));
        assertEquals(ColonyUiData.LogFilter.ALERT, ColonyUiData.filterOf(ColonyEventCategory.RAID));
        assertEquals(ColonyUiData.LogFilter.ALERT, ColonyUiData.filterOf(ColonyEventCategory.PERMISSION));
        int covered = 0;
        for (ColonyUiData.LogFilter f : ColonyUiData.LogFilter.values()) {
            if (f != ColonyUiData.LogFilter.ALL) {
                covered += ColonyUiData.categoriesOf(f).size();
            }
        }
        assertEquals(ColonyEventCategory.values().length, covered, "every category is in exactly one chip");
        assertEquals(ColonyEventCategory.values().length, ColonyUiData.categoriesOf(ColonyUiData.LogFilter.ALL).size());
    }

    @Tag("fast")
    @Test
    void logRowsCarryIconTimestampAndFiltersApply() {
        ColonySite site = new com.hycolonies.core.ColonyWorldRegistry().registerPlayerColony("c1", "Vale", 0, 64, 0, ColonySpecialization.MIXED);
        var log = site.getEventLog();
        log.add(1, ColonyEventCategory.BUILDING, "Casa iniciada", null, null);
        log.add(2, ColonyEventCategory.GROWTH, "Marco", null, null);
        log.add(2, ColonyEventCategory.COLONIST, "Colono chegou", null, "Ana");
        log.add(3, ColonyEventCategory.WAREHOUSE, "Estoque", null, null);
        log.add(3, ColonyEventCategory.RAID, "Ataque", null, null);
        assertEquals(5, ColonyUiData.filterLog(log, ColonyUiData.LogFilter.ALL).size());
        assertEquals("Ataque", ColonyUiData.filterLog(log, ColonyUiData.LogFilter.ALL).get(0).getMessage(), "newest first");
        assertEquals(2, ColonyUiData.filterLog(log, ColonyUiData.LogFilter.BUILD).size());
        assertEquals(1, ColonyUiData.filterLog(log, ColonyUiData.LogFilter.COLONIST).size());
        assertEquals(1, ColonyUiData.filterLog(log, ColonyUiData.LogFilter.RESOURCE).size());
        assertEquals(1, ColonyUiData.filterLog(log, ColonyUiData.LogFilter.ALERT).size());
        var row = ColonyUiData.logRow(ColonyUiData.filterLog(log, ColonyUiData.LogFilter.COLONIST).get(0));
        assertEquals("Icons/Event_Colonist.png", row.icon());
        assertTrue(row.timestamp().startsWith("Dia 2"));
        assertEquals("por Ana", row.detail());
        assertEquals("Icons/Event_Milestone.png", ColonyUiData.logRow(ColonyUiData.filterLog(log, ColonyUiData.LogFilter.BUILD).get(0)).icon());
        assertTrue(exists("Common/UI/Custom/HyColonies/" + row.icon()));
        assertEquals(5, ColonyUiData.pageOf(ColonyUiData.filterLog(log, null), 9, 12).size());
    }

    @Tag("content")
    @Test
    void buildingIconsMarkersAndKpis() {
        for (BuildingType t : BuildingType.values()) {
            assertTrue(exists("Common/UI/Custom/HyColonies/" + ColonyUiData.buildingIcon(t)), t.name());
            assertTrue(exists("Common/UI/Custom/HyColonies/" + ColonyUiData.planMarker(t)), t.name());
        }
        assertTrue(exists("Common/UI/Custom/HyColonies/" + ColonyUiData.COLONY_CENTER_MARKER));
        ColonySite site = new com.hycolonies.core.ColonyWorldRegistry().registerPlayerColony("c1", "Vale", 0, 64, 0, ColonySpecialization.MIXED);
        var k = ColonyUiData.kpis(site);
        assertTrue(k.population() >= 0);
        assertTrue(k.avgMoodPct() >= 0 && k.avgMoodPct() <= 100);
        var w = ColonyUiData.warehouse(site, ColonyUiData.StockCategory.ALL);
        assertNotNull(w.stock());
        assertEquals(0, w.capacityPct() >= 0 ? 0 : 1);
        assertEquals(ColonyUiData.StockCategory.TOOLS, ColonyUiData.categoryOf("Tool_Hammer_Crude"));
        assertEquals(ColonyUiData.StockCategory.CONSTRUCTION, ColonyUiData.categoryOf("Wood_Oak_Trunk"));
        assertEquals(ColonyUiData.StockCategory.FOOD, ColonyUiData.categoryOf("Food_Bread"));
    }

    private static String cap(String key) {
        StringBuilder sb = new StringBuilder();
        boolean c = true;
        for (char ch : key.toCharArray()) {
            if (ch == '_') { c = true; sb.append(ch); }
            else { sb.append(c ? Character.toUpperCase(ch) : ch); c = false; }
        }
        return sb.toString();
    }

    @Tag("content")
    @Test
    void bannerNameUsesHycoloniesLangPrefixAndFlagTextIsLean() throws Exception {
        String item = res("Server/Item/Items/HyColonies/HyColonies_Colony_Banner.json");
        Matcher key = Pattern.compile("\"TranslationProperties\"\\s*:\\s*\\{[^}]*\"Name\"\\s*:\\s*\"([^\"]+)\"").matcher(item);
        assertTrue(key.find(), "banner item declares a translation name");
        String langKey = key.group(1);
        assertTrue(langKey.startsWith("hycolonies."), langKey);
        String shortKey = langKey.substring("hycolonies.".length());
        assertTrue(res("Server/Languages/en-US/hycolonies.lang").contains(shortKey + "="), langKey);
        ColonySite site = new com.hycolonies.core.ColonyWorldRegistry().registerPlayerColony("c1", "Vale", 0, 64, 0, ColonySpecialization.MIXED);
        String d = com.hycolonies.core.flag.FlagService.describe(site);
        assertFalse(d.isBlank());
        assertFalse(d.contains("Furniture_Human_Ruins_Banner"));
        Matcher m = Pattern.compile("Blocks/HyColonies/Banners/[A-Za-z0-9_/]+\\.png").matcher(d);
        while (m.find()) {
            assertTrue(exists("Common/" + m.group()), "texture printed by flag command must be packaged: " + m.group());
        }
    }

    @Tag("content")
    @Test
    void newScreensExistAndUiReferencesResolve() throws Exception {
        String[] pages = {"HyColoniesWarehouse", "HyColoniesFlagEditor", "HyColoniesCaneMenu", "HyColoniesTabBar",
                "HyColoniesWarehouseStockRow", "HyColoniesWarehouseRequestRow", "HyColoniesWarehouseCourierRow",
                "HyColoniesMaterialRow", "HyColoniesOverview", "HyColoniesEventLog", "HyColoniesEventLogRow",
                "HyColoniesBuildingRow", "HyColoniesBuildingInspector", "HyColoniesColonistRow", "HyColoniesCityPlan"};
        Pattern tex = Pattern.compile("\"(\\.\\./[^\"]+|[A-Za-z0-9_]+\\.png)\"");
        for (String page : pages) {
            String ui = res("Common/UI/Custom/Pages/" + page + ".ui");
            int depth = 0;
            for (char ch : ui.toCharArray()) {
                if (ch == '{') depth++;
                if (ch == '}') depth--;
                assertTrue(depth >= 0, page + " closes too many braces");
            }
            assertEquals(0, depth, page + " unbalanced braces");
            Matcher m = tex.matcher(ui);
            while (m.find()) {
                String ref = m.group(1);
                String path = ref.startsWith("../") ? "Common/UI/Custom/" + ref.substring(3)
                        : "Common/UI/Custom/Pages/" + ref;
                assertTrue(exists(path), page + " references missing " + ref);
            }
            Set<String> ids = new HashSet<>();
            Matcher id = Pattern.compile("(?<![0-9A-Za-z_\"(,:\\\s])#([A-Za-z][A-Za-z0-9_]*)").matcher(ui);
            while (id.find()) {
                assertTrue(ids.add(id.group(1)), page + " duplicate id #" + id.group(1));
            }
        }
        String log = res("Common/UI/Custom/Pages/HyColoniesEventLog.ui");
        for (String chip : new String[]{"#FilterAll", "#FilterBuild", "#FilterColonist", "#FilterResource", "#FilterAlert"}) {
            assertTrue(log.contains(chip), chip);
        }
        String theme = res("Common/UI/Custom/HyColonies/HyColoniesTheme.ui");
        Matcher tm = Pattern.compile("TexturePath: \"([^\"]+)\"|Background: \"([^\"]+\\.png)\"").matcher(theme);
        while (tm.find()) {
            String ref = tm.group(1) != null ? tm.group(1) : tm.group(2);
            assertTrue(exists("Common/UI/Custom/HyColonies/" + ref), "theme references missing " + ref);
        }
    }
}
