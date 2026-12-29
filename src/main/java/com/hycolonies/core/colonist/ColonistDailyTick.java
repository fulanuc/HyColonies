package com.hycolonies.core.colonist;

import com.hycolonies.core.ColonyEconomyState;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.Commodity;
import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.building.NativeVillageDevelopment;
import com.hycolonies.core.building.StoredItemEntry;
import com.hycolonies.core.request.ColonyRequest;
import com.hycolonies.core.request.RequestCategory;
import com.hycolonies.core.request.RequestManager;

import java.util.Optional;

/**
 * Daily simulation tick for individual colonists inside an active {@link ColonySite}.
 * Synchronizes roster size, consumes personal food from {@link ColonistInventory} (or opens a
 * {@link RequestCategory#FOOD} request when hungry), checks worker tools, updates saturation &
 * happiness, and awards daily work XP plus slow Intelligence growth.
 */
public final class ColonistDailyTick {

    private static final double BASE_DAILY_WORK_XP = 12.0;
    private static final double DAILY_INTELLIGENCE_XP = 1.5;
    public static final String DEFAULT_FOOD_ITEM_ID = "Food_Bread";

    private ColonistDailyTick() {
    }

    public static void tickSite(long worldSeed, ColonySite site, long currentDay) {
        tickSite(worldSeed, site, currentDay, 1.0);
    }

    public static void tickSite(long worldSeed, ColonySite site, long currentDay, double xpFactor) {
        if (site == null) {
            return;
        }
        double xpScale = Math.max(0.0, Math.min(1.0, xpFactor));
        // Roster sync happens once per day in WorldTimeCoordinator (before this tick for active sites).
        if (site.getColonists().isEmpty()) {
            return;
        }

        ColonyEconomyState eco = site.getEconomy();
        double foodStock = eco.getStock(Commodity.FOOD);
        double prosperity = eco.getProsperityIndex();
        ColonySpecialization spec = site.getSpecialization();
        boolean logisticsActive = site.isRequestDrivenBuilding() && !NativeVillageDevelopment.isNpcSettlement(site);

        for (ColonistRecord colonist : site.getColonists()) {
            // 1. Eat from personal inventory if hungry, else fall back to colony food reserves / open FOOD request
            boolean atePersonalFood = false;
            if (colonist.getSaturation() <= 10.0) {
                Optional<StoredItemEntry> foodSlot = colonist.getInventory().findFirstMatching(ColonistInventory::isFoodItemId);
                if (foodSlot.isPresent()) {
                    colonist.getInventory().removeItem(foodSlot.get().getItemId(), 1);
                    colonist.setSaturation(colonist.getSaturation() + 6.0);
                    atePersonalFood = true;
                } else if (logisticsActive) {
                    RequestManager.createRequest(
                            site,
                            ColonyRequest.RequesterType.COLONIST,
                            colonist.getId(),
                            colonist.getWorkBuildingId(),
                            colonist.getId(),
                            RequestCategory.FOOD,
                            DEFAULT_FOOD_ITEM_ID,
                            2,
                            70,
                            currentDay,
                            null
                    );
                }
            }

            if (!atePersonalFood && eatFromWarehouse(site)) {
                // Real food produced by the Farm and stored in the Warehouse (chests / ledger).
                colonist.setSaturation(colonist.getSaturation() + 6.0);
                atePersonalFood = true;
            }

            if (!atePersonalFood) {
                if (foodStock > 5.0) {
                    colonist.setSaturation(colonist.getSaturation() + 1.5);
                } else if (foodStock <= 0.0) {
                    colonist.setSaturation(colonist.getSaturation() - 4.0);
                } else {
                    colonist.setSaturation(colonist.getSaturation() - 0.75);
                }
            }

            // 1b. Worker tool request when logistics are enabled
            if (logisticsActive && colonist.getWorkBuildingId() != null) {
                String neededTool = defaultToolForRole(colonist.getRole());
                if (neededTool != null && !colonist.getInventory().hasAnyMatching(ColonistInventory::isToolItemId)) {
                    RequestManager.createRequest(
                            site,
                            ColonyRequest.RequesterType.COLONIST,
                            colonist.getId(),
                            colonist.getWorkBuildingId(),
                            colonist.getId(),
                            RequestCategory.TOOL,
                            neededTool,
                            1,
                            65,
                            currentDay,
                            null
                    );
                }
            }

            // 2. Smoothly trend happiness toward colony prosperity & food health
            double targetHappiness = Math.max(2.5, Math.min(9.5, 4.5 + (prosperity / 20.0) + (foodStock > 10.0 ? 1.0 : -1.0)));
            double updatedHappiness = colonist.getHappiness() + (targetHappiness - colonist.getHappiness()) * 0.25;
            colonist.setHappiness(Math.round(updatedHappiness * 100.0) / 100.0);
            boolean housed = colonist.getHomeBuildingId() != null
                    && site.findBuilding(colonist.getHomeBuildingId())
                    .map(h -> com.hycolonies.core.housing.HousingRegistry.capacity(h) > 0).orElse(false);
            if (!housed) {
                double next = Math.min(2.0, colonist.getHomelessPenalty() + 0.5);
                double delta = next - colonist.getHomelessPenalty();
                colonist.setHomelessPenalty(next);
                colonist.setHappiness(colonist.getHappiness() - delta);
            } else if (colonist.getHomelessPenalty() > 0.0) {
                colonist.setHappiness(colonist.getHappiness() + colonist.getHomelessPenalty());
                colonist.setHomelessPenalty(0.0);
            }

            // 3. Award daily work XP (skipped automatically if saturation <= 0)
            double specBonus = roleMatchesSpecialization(colonist.getRole(), spec) ? 1.20 : 1.0;
            double moodFactor = 0.75 + (colonist.getHappiness() / 20.0);
            double dailyBaseXp = BASE_DAILY_WORK_XP * specBonus * moodFactor * xpScale;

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
                    DAILY_INTELLIGENCE_XP * xpScale,
                    colonist.getHousingLevel()
            );
        }
    }

    public static String defaultToolForRole(WorkerRole role) {
        // Real vanilla 0.8.3 ids (crude tier); see NativeToolPalette.
        return NativeToolPalette.defaultToolForRole(role);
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

    /**
     * Takes one real food item (Food_Bread first, then wheat) from the Warehouse ledger, which mirrors
     * the real Warehouse chests. Returns false when the Warehouse has no food (old-save fallback:
     * the abstract colony FOOD stock is then used by the caller).
     */
    public static boolean eatFromWarehouse(ColonySite site) {
        if (site == null) {
            return false;
        }
        for (String id : new String[]{DEFAULT_FOOD_ITEM_ID, com.hycolonies.core.farming.FarmerEngine.WHEAT_ITEM_ID}) {
            if (com.hycolonies.core.building.WarehouseStorageService.countStoredItem(site, id) > 0
                    && com.hycolonies.core.building.WarehouseStorageService.withdrawStoredItem(site, id, 1) > 0) {
                site.getPendingFoodWithdrawals().merge(id, 1, Integer::sum);
                return true;
            }
        }
        return false;
    }
}
