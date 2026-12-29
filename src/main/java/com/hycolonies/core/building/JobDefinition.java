package com.hycolonies.core.building;

import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.colonist.ColonistProgression;
import com.hycolonies.core.colonist.ColonistSkill;

import java.util.Optional;

/**
 * Links a work {@link BuildingType} to its {@link WorkerRole}, skill pair, and slot scaling.
 */
public record JobDefinition(
        BuildingType buildingType,
        WorkerRole role,
        ColonistSkill primarySkill,
        ColonistSkill secondarySkill,
        double baseDailyWorkXp
) {
    public int slotsForLevel(int buildingLevel) {
        return Math.max(0, buildingLevel);
    }

    public static Optional<JobDefinition> forBuilding(BuildingType type) {
        if (type == null || !type.isWorkBuilding()) {
            return Optional.empty();
        }
        WorkerRole role = type.getWorkerRole();
        ColonistProgression.RoleSkillPair pair = ColonistProgression.jobSkills(role);
        double xp = switch (role) {
            case BUILDER -> 14.0;
            case FARMER -> 11.0;
            case LOGGER -> 11.0;
            default -> 10.0;
        };
        return Optional.of(new JobDefinition(type, role, pair.primary(), pair.secondary(), xp));
    }
}
