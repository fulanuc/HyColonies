package com.hycolonies.core;

/**
 * State machine driving abandoned ruins through staged revitalization, failure setbacks,
 * cooldown recovery, and promotion to living colonies.
 */
public class RevitalizationEngine {

    private static final long FAILURE_ROLL_SALT = 0x7F4A7C15D2E8109BL;

    private final int stageDurationDays;
    private final double failureChancePerStage;
    private final int failureCooldownDays;
    private StageAdvanceGate stageAdvanceGate;

    /** Gate consulted before a reviving site completes its current stage. */
    public interface StageAdvanceGate {
        boolean allowStageAdvance(ColonyWorldRegistry registry, ColonySite site);
    }

    public void setStageAdvanceGate(StageAdvanceGate gate) {
        this.stageAdvanceGate = gate;
    }

    public RevitalizationEngine(int stageDurationDays, double failureChancePerStage, int failureCooldownDays) {
        this.stageDurationDays = Math.max(1, stageDurationDays);
        this.failureChancePerStage = Math.max(0.0, Math.min(1.0, failureChancePerStage));
        this.failureCooldownDays = Math.max(1, failureCooldownDays);
    }

    public void tickSite(ColonyWorldRegistry registry, ColonySite site, long currentDay) {
        ColonyStage stage = site.getStage();
        if (stage == ColonyStage.DORMANT_RUIN || stage == ColonyStage.THRIVING_COLONY) {
            return;
        }

        if (stage == ColonyStage.FAILED_RUIN) {
            int remaining = site.getFailureCooldownDays();
            if (remaining > 1) {
                site.setFailureCooldownDays(remaining - 1);
            } else {
                site.setFailureCooldownDays(0);
                site.setStageProgressDays(0);
                site.setStage(ColonyStage.SELECTED_FOR_REVIVAL);
            }
            return;
        }

        if (!stage.isReviving()) {
            return;
        }

        int progress = site.getStageProgressDays() + 1;
        if (progress < stageDurationDays) {
            site.setStageProgressDays(progress);
            return;
        }

        if (stageAdvanceGate != null && !stageAdvanceGate.allowStageAdvance(registry, site)) {
            // Held by the growth governor: stay one day short of completing this stage.
            site.setStageProgressDays(stageDurationDays - 1);
            return;
        }

        site.setStageProgressDays(0);

        // Evaluate setback risk on active construction stages (PIONEERS_ARRIVED .. ESTABLISHING_WAREHOUSE)
        if (stage != ColonyStage.SELECTED_FOR_REVIVAL && failureChancePerStage > 0.0) {
            long hash = DeterministicRandom.seedForEvent(
                    registry.getWorldSeed(),
                    currentDay,
                    site.getId() + ":" + stage.name() + ":" + site.getRevivalAttempts(),
                    FAILURE_ROLL_SALT
            );
            double roll = DeterministicRandom.unitDouble(hash);
            // Slight bonus on retries so failed ruins have better odds on subsequent attempts
            double effectiveFailure = Math.max(0.02, failureChancePerStage - (site.getRevivalAttempts() * 0.03));
            if (roll < effectiveFailure) {
                failRevitalization(site);
                return;
            }
        }

        ColonyStage next = stage.nextRevivalStage();
        if (stage == ColonyStage.SELECTED_FOR_REVIVAL) {
            site.incrementRevivalAttempts();
        }
        site.setStage(next);
        applyStageMilestoneRewards(site, next);
    }

    private void failRevitalization(ColonySite site) {
        site.setStage(ColonyStage.FAILED_RUIN);
        site.setFailureCooldownDays(failureCooldownDays);
        site.setStageProgressDays(0);
        ColonyEconomyState eco = site.getEconomy();
        eco.setColonists(Math.max(0, eco.getColonists() / 3));
        eco.addStock(Commodity.FOOD, -eco.getStock(Commodity.FOOD) * 0.35, true);
        eco.addStock(Commodity.TIMBER, -eco.getStock(Commodity.TIMBER) * 0.25, true);
        eco.rebalanceWorkers(site.getSpecialization());
        eco.recomputeDerivedMetrics();
    }

    private void applyStageMilestoneRewards(ColonySite site, ColonyStage newStage) {
        ColonyEconomyState eco = site.getEconomy();
        switch (newStage) {
            case PIONEERS_ARRIVED -> {
                if (com.hycolonies.core.housing.PopulationCap.population(site) == 0) {
                    // Founding pioneers of an empty ruin: they are needed to build the first houses.
                    eco.setColonists(Math.min(com.hycolonies.core.housing.PopulationCap.FOUNDING_PIONEERS,
                            com.hycolonies.core.housing.PopulationCap.configuredCap()));
                } else {
                    milestone(site, 4, false);
                }
                eco.addStock(Commodity.FOOD, 25.0, true);
                eco.addStock(Commodity.TIMBER, 20.0, true);
                eco.addTreasury(45.0, true);
            }
            case REBUILDING_HALL -> {
                milestone(site, 6, false);
                eco.addStock(Commodity.STONE, 25.0, true);
                eco.addTreasury(35.0, true);
            }
            case BUILDING_WORKSHOPS -> {
                milestone(site, 8, false);
                milestone(site, 2, true);
                eco.addStock(Commodity.ORE, 15.0, true);
                eco.addStock(Commodity.CRAFTED_GOODS, 10.0, true);
            }
            case ESTABLISHING_WAREHOUSE -> {
                milestone(site, 10, false);
                milestone(site, 3, true);
                eco.addStock(Commodity.FOOD, 30.0, true);
                eco.addTreasury(60.0, true);
            }
            case THRIVING_COLONY -> {
                milestone(site, 12, false);
                milestone(site, 4, true);
                eco.addTreasury(100.0, true);
            }
            default -> {
                // no milestone bonus
            }
        }
        eco.rebalanceWorkers(site.getSpecialization());
        eco.recomputeDerivedMetrics();
    }

    private static void milestone(ColonySite site, int minimum, boolean nativeResidents) {
        ColonyEconomyState eco = site.getEconomy();
        int current = nativeResidents ? eco.getNativeResidents() : eco.getColonists();
        if (current < minimum) {
            com.hycolonies.core.housing.PopulationCap.admit(site, minimum - current, nativeResidents);
        }
    }
}
