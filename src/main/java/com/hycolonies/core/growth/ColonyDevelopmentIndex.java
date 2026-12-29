package com.hycolonies.core.growth;

import com.hycolonies.core.ColonyEconomyState;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonyStage;
import com.hycolonies.core.Commodity;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.colonist.ColonistProgression;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.colonist.ColonistSkill;

/**
 * Single "development level" (0..100) describing how sophisticated a colony is.
 * Combines era/stage, house and work-building upgrade levels, population, colonist skills and wealth.
 */
public final class ColonyDevelopmentIndex {

    public static final double STAGE_WEIGHT = 30.0;
    public static final double BUILDING_WEIGHT = 25.0;
    public static final double POPULATION_WEIGHT = 20.0;
    public static final double SKILL_WEIGHT = 15.0;
    public static final double WEALTH_WEIGHT = 10.0;

    private static final double POPULATION_REFERENCE = 36.0;
    private static final double WEALTH_REFERENCE = 3000.0;

    private ColonyDevelopmentIndex() {
    }

    public static double score(ColonySite site) {
        if (site == null) {
            return 0.0;
        }
        double stage = stageProgress(site.getStage());
        double buildings = buildingProgress(site);
        double population = Math.min(1.0, site.getEconomy().getTotalPopulation() / POPULATION_REFERENCE);
        double skills = skillProgress(site);
        double wealth = wealthProgress(site.getEconomy());
        double total = STAGE_WEIGHT * stage
                + BUILDING_WEIGHT * buildings
                + POPULATION_WEIGHT * population
                + SKILL_WEIGHT * skills
                + WEALTH_WEIGHT * wealth;
        return Math.round(total * 100.0) / 100.0;
    }

    /** Era/stage progress in 0..1. */
    public static double stageProgress(ColonyStage stage) {
        if (stage == null) {
            return 0.0;
        }
        return switch (stage) {
            case DORMANT_RUIN -> 0.0;
            case FAILED_RUIN -> 0.05;
            case SELECTED_FOR_REVIVAL -> 0.10;
            case PIONEERS_ARRIVED -> 0.25;
            case REBUILDING_HALL -> 0.40;
            case BUILDING_WORKSHOPS -> 0.55;
            case ESTABLISHING_WAREHOUSE -> 0.75;
            case THRIVING_COLONY -> 1.0;
        };
    }

    /** Average house + work-building upgrade level, normalized to 0..1. */
    public static double buildingProgress(ColonySite site) {
        if (!site.getBuildings().isEmpty()) {
            double houseSum = 0.0;
            int houseCount = 0;
            double workSum = 0.0;
            int workCount = 0;
            double townHallLevel = site.getTownHallLevel();
            for (ColonyBuilding b : site.getBuildings()) {
                if (b == null || b.getLevel() <= 0) {
                    continue;
                }
                if (b.getType().isResidential()) {
                    houseSum += b.getLevel();
                    houseCount++;
                } else if (b.getType().isWorkBuilding() || b.getType().isStorageBuilding()) {
                    workSum += b.getLevel();
                    workCount++;
                }
            }
            double avgHouse = houseCount > 0 ? houseSum / houseCount : townHallLevel;
            double avgWork = workCount > 0 ? workSum / workCount : townHallLevel;
            double composite = (townHallLevel * 0.4) + (avgHouse * 0.3) + (avgWork * 0.3);
            return Math.min(1.0, composite / BuildingType.MAX_LEVEL);
        }
        double housing;
        double work;
        if (site.getColonists().isEmpty()) {
            housing = stageHousingLevel(site.getStage());
            work = stageWorkBuildingLevel(site.getStage());
        } else {
            double h = 0.0;
            double w = 0.0;
            int n = 0;
            for (ColonistRecord c : site.getColonists()) {
                if (c == null) {
                    continue;
                }
                h += c.getHousingLevel();
                w += c.getWorkBuildingLevel();
                n++;
            }
            if (n == 0) {
                housing = stageHousingLevel(site.getStage());
                work = stageWorkBuildingLevel(site.getStage());
            } else {
                housing = h / n;
                work = w / n;
            }
        }
        double max = ColonistProgression.MAX_HOUSING_LEVEL;
        return Math.min(1.0, ((housing + work) / 2.0) / max);
    }

    public static int stageHousingLevel(ColonyStage stage) {
        return com.hycolonies.core.colonist.ColonistFactory.stageHousingLevel(stage);
    }

    public static int stageWorkBuildingLevel(ColonyStage stage) {
        return com.hycolonies.core.colonist.ColonistFactory.stageWorkBuildingLevel(stage);
    }

    private static double skillProgress(ColonySite site) {
        double sum = 0.0;
        int n = 0;
        for (ColonistRecord c : site.getColonists()) {
            if (c == null) {
                continue;
            }
            for (ColonistSkill skill : ColonistSkill.values()) {
                sum += c.getSkillLevel(skill);
                n++;
            }
        }
        if (n == 0) {
            return 0.0;
        }
        double avg = sum / n;
        return Math.max(0.0, Math.min(1.0, (avg - ColonistProgression.MIN_LEVEL)
                / (double) (ColonistProgression.MAX_LEVEL - ColonistProgression.MIN_LEVEL)));
    }

    private static double wealthProgress(ColonyEconomyState eco) {
        double treasury = Math.max(0.0, eco.getTreasuryHyCoins());
        double stockValue = 0.0;
        for (Commodity c : Commodity.values()) {
            stockValue += eco.getStock(c) * c.getBasePrice();
        }
        double wealth = treasury + stockValue * 0.5;
        return Math.min(1.0, Math.sqrt(wealth / WEALTH_REFERENCE));
    }
}
