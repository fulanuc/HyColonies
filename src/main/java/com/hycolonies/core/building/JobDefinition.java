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
    /** One worker per completed work building, at every level. */
    public int slotsForLevel(int buildingLevel) {
        return buildingLevel > 0 ? 1 : 0;
    }

    /** The two exclusive specialties of a mine: a mine employs one or the other. */
    public enum MineSpecialty { MINER, QUARRY }

    /**
     * Shared assignment check for a mine. All specialties use the same single position.
     * Existing workers are never removed by this check.
     */
    public static boolean mineAccepts(int buildingLevel, java.util.Collection<String> assigned, MineSpecialty specialty) {
        return specialty != null && buildingLevel > 0 && (assigned == null || assigned.isEmpty());
    }

    /** Couriers a completed warehouse can be associated with. These are not warehouse job slots. */
    public static int warehouseCourierAssociations(int buildingLevel) {
        return buildingLevel > 0 ? 2 * Math.min(BuildingType.MAX_LEVEL, buildingLevel) : 0;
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
