package com.hycolonies.core.request;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.BuildOrder;
import com.hycolonies.core.building.BuildStage;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.NativeVillageDevelopment;
import com.hycolonies.core.building.PhysicalBuilderEngine;
import com.hycolonies.core.colonist.ColonistRecord;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Integrates the Builder's block-by-block construction and repair orders with the
 * asynchronous {@link RequestManager}.
 * <p>
 * For player colonies with {@link ColonySite#isRequestDrivenBuilding()} enabled, the Builder
 * computes the exact block items needed for each {@link BuildStage}, opens requests to the
 * Warehouse (fulfilled by Couriers or surfaced to the Player), and verifies delivery before
 * placing blocks. NPC villages auto-resolve abstractly without player involvement.
 */
public final class BuilderMaterialRequestService {

    public static final int BUILDER_REQUEST_PRIORITY = 80;
    public static final int TOWN_HALL_REQUEST_PRIORITY = 100;

    private BuilderMaterialRequestService() {
    }

    /**
     * Computes exact block item counts needed across the entire build plan for {@code order}.
     */
    public static Map<String, Integer> computePlanMaterials(
            ColonyBuilding building,
            BuildingBlueprint blueprint,
            int targetLevel
    ) {
        Map<String, Integer> totals = new LinkedHashMap<>();
        List<PhysicalBuilderEngine.PlannedBlock> plan =
                PhysicalBuilderEngine.orderedBuildPlan(building, blueprint, targetLevel);
        for (PhysicalBuilderEngine.PlannedBlock pb : plan) {
            if (pb.material() == null || pb.material() == BlueprintMaterial.AIR) {
                continue;
            }
            String itemId = pb.material().defaultItemId();
            if (!itemId.isBlank()) {
                totals.merge(itemId, 1, Integer::sum);
            }
        }
        return totals;
    }

    /**
     * Computes exact block item counts needed for a specific {@link BuildStage} of {@code plan}.
     */
    public static Map<String, Integer> computeStageMaterials(
            List<PhysicalBuilderEngine.PlannedBlock> plan,
            BuildStage stage
    ) {
        Map<String, Integer> totals = new LinkedHashMap<>();
        if (plan == null || stage == null) {
            return totals;
        }
        for (PhysicalBuilderEngine.PlannedBlock pb : plan) {
            if (pb.stage() != stage || pb.material() == null || pb.material() == BlueprintMaterial.AIR) {
                continue;
            }
            String itemId = pb.material().defaultItemId();
            if (!itemId.isBlank()) {
                totals.merge(itemId, 1, Integer::sum);
            }
        }
        return totals;
    }

    /**
     * Ensures material requests exist for the current stage of {@code order}, checks whether
     * all materials for this stage have been delivered, and returns {@code true} when ready to build.
     */
    public static boolean ensureStageMaterialsReady(
            ColonySite site,
            ColonyBuilding building,
            BuildingBlueprint blueprint,
            BuildOrder order,
            ColonistRecord builder,
            List<PhysicalBuilderEngine.PlannedBlock> plan,
            BuildStage stage,
            long currentDay,
            WarehouseChestAccessor chestAccessor
    ) {
        if (site == null || order == null || stage == null || stage == BuildStage.CLEAR || stage == BuildStage.COMPLETE) {
            return true;
        }
        // NPC villages auto-resolve abstractly
        if (NativeVillageDevelopment.isNpcSettlement(site)) {
            return true;
        }
        // Only enforce real block requests when request-driven building is enabled on the site
        if (!site.isRequestDrivenBuilding()) {
            return true;
        }

        // Populate full order material manifest once (for Clipboard / Resource Scroll)
        if (order.getRequiredMaterials().isEmpty()) {
            Map<String, Integer> allMats = computePlanMaterials(building, blueprint, order.getToLevel());
            for (Map.Entry<String, Integer> e : allMats.entrySet()) {
                order.setRequiredMaterial(e.getKey(), e.getValue());
            }
        }

        Map<String, Integer> stageNeeded = computeStageMaterials(plan, stage);
        if (stageNeeded.isEmpty()) {
            return true;
        }

        // Compute cumulative required up to and including this stage
        Map<String, Integer> cumulativeNeeded = new LinkedHashMap<>();
        for (PhysicalBuilderEngine.PlannedBlock pb : plan) {
            if (pb.stage().getOrder() <= stage.getOrder()
                    && pb.material() != null
                    && pb.material() != BlueprintMaterial.AIR) {
                String itemId = pb.material().defaultItemId();
                if (!itemId.isBlank()) {
                    cumulativeNeeded.merge(itemId, 1, Integer::sum);
                }
            }
        }

        int priority = building.getType() == com.hycolonies.core.building.BuildingType.TOWN_HALL
                ? TOWN_HALL_REQUEST_PRIORITY
                : BUILDER_REQUEST_PRIORITY;
        String builderId = builder != null ? builder.getId() : order.getAssignedBuilderId();

        boolean allReady = true;
        StringBuilder missingDesc = new StringBuilder();
        boolean openedAny = false;

        for (Map.Entry<String, Integer> entry : cumulativeNeeded.entrySet()) {
            String itemId = entry.getKey();
            int needed = entry.getValue();
            int delivered = order.getDeliveredMaterial(itemId);
            int deficit = needed - delivered;
            if (deficit <= 0) {
                continue;
            }
            // Check if builder already carries these blocks in personal inventory
            if (builder != null) {
                int inInv = builder.getInventory().countItem(itemId);
                if (inInv > 0) {
                    int take = Math.min(deficit, inInv);
                    order.recordDeliveredMaterial(itemId, take);
                    deficit -= take;
                }
            }
            if (deficit <= 0) {
                continue;
            }
            allReady = false;
            if (missingDesc.length() > 0) {
                missingDesc.append(", ");
            }
            missingDesc.append(deficit).append("x ").append(itemId);

            RequestManager.createRequest(
                    site,
                    ColonyRequest.RequesterType.BUILD_ORDER,
                    order.getId(),
                    building.getId(),
                    builderId,
                    RequestCategory.ITEM,
                    itemId,
                    deficit,
                    priority,
                    currentDay,
                    null
            );
            openedAny = true;
        }

        if (openedAny) {
            RequestManager.resolveAll(site, currentDay, chestAccessor);
        }

        if (allReady) {
            order.setBlockedReason(null);
            return true;
        } else {
            order.setBlockedReason("Aguardando materiais (" + stage + "): " + missingDesc);
            return false;
        }
    }
}
