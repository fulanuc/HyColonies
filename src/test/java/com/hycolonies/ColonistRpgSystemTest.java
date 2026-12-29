package com.hycolonies;

import com.hycolonies.core.CaravanSystem;
import com.hycolonies.core.ColonyPersistenceCodec;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.RevitalizationEngine;
import com.hycolonies.core.ThreatDirector;
import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.WorldTimeCoordinator;
import com.hycolonies.core.colonist.ColonistFactory;
import com.hycolonies.core.colonist.ColonistProgression;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.colonist.ColonistSkill;
import com.hycolonies.hytale.ColonistNameplateSync;
import com.hycolonies.hytale.HyColoniesCommandHandler;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ColonistRpgSystemTest {

    @Tag("fast")
    @Test
    void xpCurveMatchesFormulaAndIsStrictlyIncreasing() {
        assertEquals(6.005, ColonistProgression.xpNeededForNext(1), 1e-6);
        assertEquals(49.645, ColonistProgression.xpNeededForNext(9), 1e-6);
        assertEquals(876.0, ColonistProgression.xpNeededForNext(50), 1e-6);
        assertEquals(4096.0, ColonistProgression.xpNeededForNext(90), 1e-6);

        double prev = 0.0;
        for (int lvl = 1; lvl <= ColonistProgression.MAX_LEVEL; lvl++) {
            double needed = ColonistProgression.xpNeededForNext(lvl);
            assertTrue(needed > prev, "XP needed must strictly increase at level " + lvl);
            prev = needed;
        }
    }

    @Tag("fast")
    @Test
    void elevenSkillsHaveValidComplementaryAndAdverseLinks() {
                for (ColonistSkill skill : ColonistSkill.values()) {
            if (skill == ColonistSkill.INTELLIGENCE) {
                assertNull(skill.complementary());
                assertNull(skill.adverse());
            } else {
                assertNotNull(skill.complementary(), skill + " must have complementary skill");
                assertNotNull(skill.adverse(), skill + " must have adverse skill");
                assertNotEquals(skill, skill.complementary());
                assertNotEquals(skill, skill.adverse());
                assertNotEquals(skill.complementary(), skill.adverse());
            }
        }
    }

    @Tag("fast")
    @Test
    void housingLevelCapRestrictsSkillLevels() {
        assertEquals(10, ColonistProgression.skillCapForHousingLevel(0));
        assertEquals(20, ColonistProgression.skillCapForHousingLevel(1));
        assertEquals(30, ColonistProgression.skillCapForHousingLevel(2));
        assertEquals(40, ColonistProgression.skillCapForHousingLevel(3));
        assertEquals(50, ColonistProgression.skillCapForHousingLevel(4));
        assertEquals(99, ColonistProgression.skillCapForHousingLevel(5));

        ColonistRecord farmer = new ColonistRecord("c1", "Alden Vane", WorkerRole.FARMER, 1, 2, 0L, false);
        ColonistProgression.awardWorkXp(farmer, 500_000.0, 2, 1, 0.0);

        assertEquals(20, farmer.getSkillLevel(ColonistSkill.STAMINA), "Primary skill must stop at housing cap 20");
        assertEquals(0.0, farmer.getSkillXp(ColonistSkill.STAMINA), 1e-9);
        assertEquals(20, farmer.getSkillLevel(ColonistSkill.ATHLETICS), "Secondary skill must stop at housing cap 20");
        assertTrue(farmer.getSkillLevel(ColonistSkill.KNOWLEDGE) <= 20);
    }

    @Tag("fast")
    @Test
    void primarySecondaryComplementaryAdverseAndMultipliersWorkCorrectly() {
        // FARMER -> primary STAMINA (comp KNOWLEDGE, adv MANA), secondary ATHLETICS (comp STRENGTH, adv DEXTERITY)
        ColonistRecord c = new ColonistRecord("c2", "Daria Stone", WorkerRole.FARMER, 4, 2, 0L, false);
        // Set all skills to level 10 (xp needed for 10->11 is 1 + 50 + 5 = 56) so we can inspect exact XP deltas
        for (ColonistSkill s : ColonistSkill.values()) {
            c.getSkill(s).setLevel(10);
            c.getSkill(s).setXp(20.0);
        }
        // Set Intelligence to 20 (+20% XP)
        c.getSkill(ColonistSkill.INTELLIGENCE).setLevel(20);

        // baseXp = 10, workLevel = 2, housingLevel = 4 -> building mult = 1 + 6/10 = 1.6
        // effectiveXp = 10 * 1.6 * 1.2 = 19.2
        double effective = ColonistProgression.awardWorkXp(c, 10.0, 2, 4, 0.0);
        assertEquals(19.2, effective, 1e-6);

        assertEquals(20.0 + 19.2, c.getSkillXp(ColonistSkill.STAMINA), 1e-6, "Primary gets +100%");
        assertEquals(20.0 + 1.92, c.getSkillXp(ColonistSkill.KNOWLEDGE), 1e-6, "Primary complementary gets +10%");
        assertEquals(20.0 - 1.92, c.getSkillXp(ColonistSkill.MANA), 1e-6, "Primary adverse gets -10%");

        assertEquals(20.0 + 9.6, c.getSkillXp(ColonistSkill.ATHLETICS), 1e-6, "Secondary gets +50%");
        assertEquals(20.0 + 0.96, c.getSkillXp(ColonistSkill.STRENGTH), 1e-6, "Secondary complementary gets +5%");
        assertEquals(20.0 - 0.96, c.getSkillXp(ColonistSkill.DEXTERITY), 1e-6, "Secondary adverse gets -5%");
    }

    @Tag("fast")
    @Test
    void zeroSaturationBlocksWorkXpGain() {
        ColonistRecord c = new ColonistRecord("c3", "Bram Flint", WorkerRole.MINER, 2, 2, 0L, false);
        c.setSaturation(0.0);
        int before = c.getSkillLevel(ColonistSkill.STRENGTH);
        double awarded = ColonistProgression.awardWorkXp(c, 100.0);
        assertEquals(0.0, awarded, 1e-9);
        assertEquals(before, c.getSkillLevel(ColonistSkill.STRENGTH));
        assertEquals(0.0, c.getSkillXp(ColonistSkill.STRENGTH), 1e-9);
    }

    @Tag("fast")
    @Test
    void nameplateFormattingCoversAllWorkerRoles() {
        for (WorkerRole role : WorkerRole.values()) {
            ColonistRecord c = new ColonistRecord("id-" + role.name(), "Rowan Vale", role, 2, 2, 0L, false);
            String plate = ColonistNameplateSync.formatLabel(c);
            assertTrue(plate.startsWith("Rowan Vale • "), "Expected colonist name prefix: " + plate);
            assertTrue(plate.contains(" • Nv "), "Expected level suffix: " + plate);
        }
    }

    @Tag("fast")
    @Test
    void persistenceRoundTripAndLegacySaveAutoSeeding(@TempDir Path tempDir) throws IOException {
        ColonyWorldRegistry registry = new ColonyWorldRegistry(4242L);
        ColonySite oakvale = registry.registerNativeVillage("oakvale", "Oakvale", 10, 64, 10, ColonySpecialization.FARMING);
        assertFalse(oakvale.getColonists().isEmpty(), "New native village should seed individual colonists immediately");
        assertEquals(oakvale.getEconomy().getTotalPopulation(), oakvale.getColonists().size());

        ColonistRecord first = oakvale.getColonists().get(0);
        first.setNpcUuid("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
        ColonistProgression.awardWorkXp(first, 85.0);

        Path saveFile = tempDir.resolve("colonists-roundtrip.json");
        ColonyPersistenceCodec.saveToFile(registry, saveFile);
        ColonyWorldRegistry reloaded = ColonyPersistenceCodec.loadFromFile(saveFile, 0L);
        assertEquals(registry, reloaded);
        assertEquals(
                "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee",
                reloaded.findSite("oakvale").orElseThrow().getColonists().get(0).getNpcUuid()
        );

        // Simulate a legacy save JSON where the "colonists" list was absent/empty
        oakvale.getColonists().clear();
        String legacyJson = ColonyPersistenceCodec.toJson(registry);
        // Strip the colonists field to emulate pre-Fase-1 save files
        String strippedJson = legacyJson.replaceAll("\"colonists\"\\s*:\\s*\\[[^\\]]*\\],?", "");
        ColonyWorldRegistry migrated = ColonyPersistenceCodec.fromJson(strippedJson);
        ColonySite migratedSite = migrated.findSite("oakvale").orElseThrow();
        assertEquals(
                migratedSite.getEconomy().getTotalPopulation(),
                migratedSite.getColonists().size(),
                "Legacy save must auto-seed individual colonists matching economy population"
        );
    }

    @Tag("fast")
    @Test
    void thirtyDaySimulationLevelsUpColonistsWithinHousingCapAndCommandsReportRoster() {
        ColonyWorldRegistry registry = new ColonyWorldRegistry(98765L);
        ColonySite colony = registry.registerPlayerColony("valeforge", "Valeforge", 0, 64, 0, ColonySpecialization.SMITHING);
        int initialSum = colony.getColonists().stream()
                .mapToInt(ColonistRecord::getOverallLevel)
                .sum();

        WorldTimeCoordinator coordinator = new WorldTimeCoordinator(
                registry,
                new RevitalizationEngine(2, 0.1, 6),
                new CaravanSystem(4, 2),
                new ThreatDirector(0.15)
        );
        coordinator.advanceDays(30);

        int afterSum = colony.getColonists().stream()
                .mapToInt(ColonistRecord::getOverallLevel)
                .sum();
        assertTrue(afterSum > initialSum, "Colonists must level up over 30 simulated days");

        for (ColonistRecord c : colony.getColonists()) {
            int cap = c.getSkillCap();
            for (ColonistSkill s : ColonistSkill.values()) {
                assertTrue(c.getSkillLevel(s) <= cap, "Skill " + s + " exceeded housing cap " + cap);
            }
        }

        HyColoniesCommandHandler handler = new HyColoniesCommandHandler(coordinator);
        String listOut = handler.execute("citizens", "valeforge");
        assertTrue(listOut.contains("Colonists of Valeforge"));
        ColonistRecord sample = colony.getColonists().get(0);
        assertTrue(listOut.contains(sample.getId()));

        String inspectOut = handler.execute("citizen", sample.getId());
        assertTrue(inspectOut.contains(sample.getName()));
        assertTrue(inspectOut.contains("[PRIM]"));
        assertTrue(inspectOut.contains("[SEC]"));
        assertTrue(inspectOut.contains("Inteligencia"));
    }
}
