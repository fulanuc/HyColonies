package com.hycolonies.core.colonist;

import com.hycolonies.core.ColonyEconomyState;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.Commodity;
import com.hycolonies.core.WorkerRole;

/**
 * Daily simulation tick for individual colonists inside an active {@link ColonySite}.
 * Synchronizes roster size, updates saturation & happiness from colony food/prosperity,
 * and awards daily work XP plus slow Intelligence growth.
 */
public final class ColonistDailyTick {

    private static final double BASE_DAILY_WORK_XP = 12.0;
    private static final double DAILY_INTELLIGENCE_XP = 1.5;

    private ColonistDailyTick() {
    }

    public static void tickSite(long worldSeed, ColonySite site, long currentDay) {
        if (site == null) {
            return;
        }
        ColonistFactory.syncRosterToPopulation(worldSeed, site, currentDay);
        if (site.getColonists().isEmpty()) {
            return;
        }

        ColonyEconomyState eco = site.getEconomy();
        double foodStock = eco.getStock(Commodity.FOOD);
        double prosperity = eco.getProsperityIndex();
        ColonySpecialization spec = site.getSpecialization();

        for (ColonistRecord colonist : site.getColonists()) {
            // 1. Update saturation from colony food reserves
            if (foodStock > 5.0) {
                colonist.setSaturation(colonist.getSaturation() + 1.5);
            } else if (foodStock <= 0.0) {
                colonist.setSaturation(colonist.getSaturation() - 4.0);
            } else {
                colonist.setSaturation(colonist.getSaturation() - 0.75);
            }

            // 2. Smoothly trend happiness toward colony prosperity & food health
            double targetHappiness = Math.max(2.5, Math.min(9.5, 4.5 + (prosperity / 20.0) + (foodStock > 10.0 ? 1.0 : -1.0)));
            double updatedHappiness = colonist.getHappiness() + (targetHappiness - colonist.getHappiness()) * 0.25;
            colonist.setHappiness(Math.round(updatedHappiness * 100.0) / 100.0);

            // 3. Award daily work XP (skipped automatically if saturation <= 0)
            double specBonus = roleMatchesSpecialization(colonist.getRole(), spec) ? 1.20 : 1.0;
            double moodFactor = 0.75 + (colonist.getHappiness() / 20.0);
            double dailyBaseXp = BASE_DAILY_WORK_XP * specBonus * moodFactor;

            ColonistProgression.awardWorkXp(
                    colonist,
                    dailyBaseXp,
                    colonist.getWorkBuildingLevel(),
                    colonist.getHousingLevel(),
                    0.0
            );

            // 4. Slow daily Intelligence gain while fed
            ColonistProgression.awardDirectSkillXp(
                    colonist,
                    ColonistSkill.INTELLIGENCE,
                    DAILY_INTELLIGENCE_XP,
                    colonist.getHousingLevel()
            );
        }
    }

    private static boolean roleMatchesSpecialization(WorkerRole role, ColonySpecialization spec) {
        if (role == null || spec == null) {
            return false;
        }
        return switch (spec) {
            case FARMING -> role == WorkerRole.FARMER;
            case MINING -> role == WorkerRole.MINER;
            case LOGGING -> role == WorkerRole.LOGGER;
            case SMITHING -> role == WorkerRole.SMITH;
            case TRADE_HUB -> role == WorkerRole.MERCHANT || role == WorkerRole.COURIER;
            case MIXED -> false;
        };
    }
}
