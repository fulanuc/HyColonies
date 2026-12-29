package com.hycolonies.core.colonist;

import com.hycolonies.core.ColonyEconomyState;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonyStage;
import com.hycolonies.core.DeterministicRandom;
import com.hycolonies.core.WorkerRole;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Deterministically creates and synchronizes individual {@link ColonistRecord} rosters
 * for each {@link ColonySite}, including backward-compatible seeding for legacy saves.
 */
public final class ColonistFactory {

    private static final long COLONIST_SEED_SALT = 0x7A3D91C5E24B80F3L;

    private static final String[] FIRST_NAMES = {
            "Alden", "Bram", "Cael", "Daria", "Elara", "Fenn", "Garrick", "Hana",
            "Ivor", "Jora", "Kaelen", "Lira", "Maren", "Nolan", "Orin", "Petra",
            "Quin", "Rowan", "Soren", "Talia", "Ulric", "Vera", "Wren", "Yara",
            "Beren", "Cora", "Doran", "Esme", "Gideon", "Helena", "Lucian", "Nadia"
    };

    private static final String[] LAST_NAMES = {
            "Vane", "Oakhart", "Stone", "Briar", "Ashford", "Vale", "brook", "Mercer",
            "Thorn", "Hawke", "Flint", "Lark", "Hale", "Reed", "Ward", "Marsh",
            "Frost", "Crest", "Miller", "Forge", "Alder", "Ridge", "Sable", "Rowe"
    };

    private ColonistFactory() {
    }

    public static int stageHousingLevel(ColonyStage stage) {
        if (stage == null) {
            return 1;
        }
        return switch (stage) {
            case DORMANT_RUIN, FAILED_RUIN, SELECTED_FOR_REVIVAL -> 0;
            case PIONEERS_ARRIVED, REBUILDING_HALL -> 1;
            case BUILDING_WORKSHOPS -> 2;
            case ESTABLISHING_WAREHOUSE -> 3;
            case THRIVING_COLONY -> 4;
        };
    }

    public static int stageWorkBuildingLevel(ColonyStage stage) {
        if (stage == null) {
            return 1;
        }
        return switch (stage) {
            case DORMANT_RUIN, FAILED_RUIN, SELECTED_FOR_REVIVAL -> 0;
            case PIONEERS_ARRIVED -> 1;
            case REBUILDING_HALL, BUILDING_WORKSHOPS -> 2;
            case ESTABLISHING_WAREHOUSE -> 3;
            case THRIVING_COLONY -> 4;
        };
    }

    /**
     * Synchronizes {@code site.getColonists()} to match {@code site.getEconomy().getTotalPopulation()}
     * and the colony's worker role distribution. Deterministic for a given {@code worldSeed + site.id + sequence}.
     */
    public static void syncRosterToPopulation(long worldSeed, ColonySite site, long currentDay) {
        if (site == null) {
            return;
        }
        ColonyEconomyState eco = site.getEconomy();
        eco.ensureMapsInitialized();
        List<ColonistRecord> roster = site.getColonists();

        int housingLvl = stageHousingLevel(site.getStage());
        int workLvl = stageWorkBuildingLevel(site.getStage());

        for (ColonistRecord existing : roster) {
            existing.ensureSkillsInitialized();
            if (housingLvl > existing.getHousingLevel()) {
                existing.setHousingLevel(housingLvl);
            }
            if (workLvl > existing.getWorkBuildingLevel()) {
                existing.setWorkBuildingLevel(workLvl);
            }
        }

        int targetPop = Math.max(0, eco.getTotalPopulation());
        if (roster.size() > targetPop) {
            while (roster.size() > targetPop) {
                roster.remove(roster.size() - 1);
            }
            return;
        }

        if (roster.size() == targetPop) {
            return;
        }

        // Count current roles in roster to fill deficits against economy.getWorkers()
        Map<WorkerRole, Integer> currentByRole = new EnumMap<>(WorkerRole.class);
        int currentNatives = 0;
        for (WorkerRole r : WorkerRole.values()) {
            currentByRole.put(r, 0);
        }
        for (ColonistRecord c : roster) {
            currentByRole.merge(c.getRole(), 1, Integer::sum);
            if (c.isNativeResident()) {
                currentNatives++;
            }
        }

        int targetNatives = eco.getNativeResidents();
        while (roster.size() < targetPop) {
            WorkerRole nextRole = pickNextDeficitRole(eco, currentByRole, roster.size());
            boolean isNative = currentNatives < targetNatives;
            ColonistRecord created = createColonist(
                    worldSeed,
                    site,
                    site.nextColonistSequence(),
                    nextRole,
                    housingLvl,
                    workLvl,
                    currentDay,
                    isNative
            );
            roster.add(created);
            currentByRole.merge(nextRole, 1, Integer::sum);
            if (isNative) {
                currentNatives++;
            }
        }
        com.hycolonies.core.housing.HousingRegistry.reconcile(site);
        com.hycolonies.core.housing.HousingRegistry.autoAssign(site);
    }

    public static ColonistRecord createColonist(
            long worldSeed,
            ColonySite site,
            int sequence,
            WorkerRole role,
            int housingLevel,
            int workBuildingLevel,
            long bornDay,
            boolean nativeResident
    ) {
        long siteHash = hashString(site.getId());
        long seed = DeterministicRandom.mix64(worldSeed ^ siteHash ^ (sequence * COLONIST_SEED_SALT));

        String first = FIRST_NAMES[DeterministicRandom.boundedInt(DeterministicRandom.mix64(seed + 1L), FIRST_NAMES.length)];
        String rawLast = LAST_NAMES[DeterministicRandom.boundedInt(DeterministicRandom.mix64(seed + 2L), LAST_NAMES.length)];
        String last = Character.toUpperCase(rawLast.charAt(0)) + rawLast.substring(1);
        String name = first + " " + last;
        String id = site.getId() + "-c" + sequence;

        ColonistRecord record = new ColonistRecord(
                id,
                name,
                role,
                housingLevel,
                workBuildingLevel,
                bornDay,
                nativeResident
        );

        int cap = ColonistProgression.skillCapForHousingLevel(housingLevel);
        ColonistProgression.RoleSkillPair pair = ColonistProgression.jobSkills(role);

        int idx = 0;
        for (ColonistSkill skill : ColonistSkill.values()) {
            long skillSeed = DeterministicRandom.mix64(seed + 17L + idx * 31L);
            int baseLevel = 1 + DeterministicRandom.boundedInt(skillSeed, 4); // 1..4
            if (skill == pair.primary()) {
                baseLevel += 2;
            } else if (skill == pair.secondary()) {
                baseLevel += 1;
            }
            int clamped = Math.min(cap, Math.max(ColonistProgression.MIN_LEVEL, baseLevel));
            record.getSkill(skill).setLevel(clamped);
            record.getSkill(skill).setXp(0.0);
            idx++;
        }

        return record;
    }

    private static WorkerRole pickNextDeficitRole(
            ColonyEconomyState eco,
            Map<WorkerRole, Integer> currentByRole,
            int fallbackIndex
    ) {
        WorkerRole bestRole = null;
        int bestDeficit = 0;
        for (WorkerRole r : WorkerRole.values()) {
            int deficit = eco.getWorkerCount(r) - currentByRole.getOrDefault(r, 0);
            if (deficit > bestDeficit) {
                bestDeficit = deficit;
                bestRole = r;
            }
        }
        if (bestRole != null) {
            return bestRole;
        }
        WorkerRole[] all = WorkerRole.values();
        return all[Math.floorMod(fallbackIndex, all.length)];
    }

    private static long hashString(String text) {
        if (text == null) {
            return 0L;
        }
        long h = 0x9E3779B97F4A7C15L;
        for (int i = 0; i < text.length(); i++) {
            h = DeterministicRandom.mix64(h ^ text.charAt(i));
        }
        return h;
    }
}
