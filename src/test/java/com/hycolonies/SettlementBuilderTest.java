package com.hycolonies;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyStage;
import com.hycolonies.core.SiteOriginType;
import com.hycolonies.hytale.SettlementBuilder;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettlementBuilderTest {

    @Test
    void everyStageAndSpecializationGeneratesNonEmptyBlueprintsAndIsIdempotent() {
        SettlementBuilder builder = new SettlementBuilder();
        ColonyStage[] stages = {
                ColonyStage.PIONEERS_ARRIVED,
                ColonyStage.REBUILDING_HALL,
                ColonyStage.BUILDING_WORKSHOPS,
                ColonyStage.ESTABLISHING_WAREHOUSE,
                ColonyStage.THRIVING_COLONY
        };

        for (ColonySpecialization spec : ColonySpecialization.values()) {
            ColonySite site = new ColonySite(
                    "site-" + spec.name().toLowerCase(),
                    "Colony " + spec.name(),
                    SiteOriginType.ABANDONED_RUIN,
                    ColonyStage.DORMANT_RUIN,
                    spec,
                    100, 64, 100, 0L
            );

            // Dormant ruin produces nothing
            assertTrue(builder.planAndMarkBuilt(site, false).isEmpty());

            for (ColonyStage stage : stages) {
                site.setStage(stage);
                List<SettlementBuilder.BlockPlacement> firstPass = builder.planAndMarkBuilt(site, false);
                assertFalse(firstPass.isEmpty(), "Expected blocks for stage " + stage + " / " + spec);
                assertEquals(stage, site.getLastBuiltStage());

                // Second pass at same stage must be idempotent (0 blocks)
                List<SettlementBuilder.BlockPlacement> repeatPass = builder.planAndMarkBuilt(site, false);
                assertTrue(repeatPass.isEmpty(), "Repeat build at " + stage + " must produce 0 blocks");
            }

            // Force rebuild regenerates all 5 tiers
            List<SettlementBuilder.BlockPlacement> forced = builder.planIncrementalBuild(site, true);
            assertTrue(forced.size() > 500, "Full forced rebuild should include all 5 tiers");
        }
    }
}
