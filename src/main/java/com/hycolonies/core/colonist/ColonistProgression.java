package com.hycolonies.core.colonist;

import com.hycolonies.core.WorkerRole;

/**
 * Clean-room skill XP curve, housing level cap, and primary/secondary/complementary/adverse
 * work XP distribution for individual colonists.
 */
public final class ColonistProgression {

    public static final int MIN_LEVEL = 1;
    public static final int MAX_LEVEL = 99;
    public static final int MAX_HOUSING_LEVEL = 5;

    public record RoleSkillPair(ColonistSkill primary, ColonistSkill secondary) {
    }

    private ColonistProgression() {
    }

    /**
     * XP required to advance from {@code level} to {@code level + 1}:
     * {@code max(1, 1 + 5*level + 0.005*level^3)}.
     */
    public static double xpNeededForNext(int level) {
        int l = Math.max(MIN_LEVEL, Math.min(MAX_LEVEL, level));
        return Math.max(1.0, 1.0 + 5.0 * l + 0.005 * l * l * l);
    }

    /**
     * Housing-based skill cap: {@code (housingLevel + 1) * 10}, reaching global MAX_LEVEL (99)
     * at max housing level (5).
     */
    public static int skillCapForHousingLevel(int housingLevel) {
        int clamped = Math.max(0, housingLevel);
        if (clamped >= MAX_HOUSING_LEVEL) {
            return MAX_LEVEL;
        }
        return Math.min(MAX_LEVEL, (clamped + 1) * 10);
    }

    /**
     * Primary (100% XP) and secondary (50% XP) skills associated with each {@link WorkerRole}.
     */
    public static RoleSkillPair jobSkills(WorkerRole role) {
        if (role == null) {
            return new RoleSkillPair(ColonistSkill.STAMINA, ColonistSkill.ATHLETICS);
        }
        return switch (role) {
            case FARMER -> new RoleSkillPair(ColonistSkill.STAMINA, ColonistSkill.ATHLETICS);
            case LOGGER -> new RoleSkillPair(ColonistSkill.STRENGTH, ColonistSkill.FOCUS);
            case MINER -> new RoleSkillPair(ColonistSkill.STRENGTH, ColonistSkill.STAMINA);
            case SMITH -> new RoleSkillPair(ColonistSkill.STRENGTH, ColonistSkill.FOCUS);
            case GUARD -> new RoleSkillPair(ColonistSkill.ADAPTABILITY, ColonistSkill.STAMINA);
            case COURIER -> new RoleSkillPair(ColonistSkill.AGILITY, ColonistSkill.ADAPTABILITY);
            case MERCHANT -> new RoleSkillPair(ColonistSkill.CREATIVITY, ColonistSkill.KNOWLEDGE);
            case BUILDER -> new RoleSkillPair(ColonistSkill.ADAPTABILITY, ColonistSkill.ATHLETICS);
        };
    }

    /**
     * Awards work XP using the colonist's own workBuildingLevel and housingLevel with no research bonus.
     */
    public static double awardWorkXp(ColonistRecord colonist, double baseXp) {
        if (colonist == null) {
            return 0.0;
        }
        return awardWorkXp(colonist, baseXp, colonist.getWorkBuildingLevel(), colonist.getHousingLevel(), 0.0);
    }

    /**
     * Awards work XP following the full formula:
     * - No XP if role is null, baseXp <= 0, or saturation <= 0.
     * - Multipliers: building levels {@code 1 + (workLevel + housingLevel) / 10},
     *   Intelligence {@code + Intelligence / 100}, and research bonus {@code 1 + researchBonus}.
     * - Distribution:
     *   - Primary: +100%, its complementary +10%, its adverse -10%.
     *   - Secondary: +50%, its complementary +5%, its adverse -5%.
     * Returns the computed effective XP pool.
     */
    public static double awardWorkXp(
            ColonistRecord colonist,
            double baseXp,
            int workBuildingLevel,
            int housingLevel,
            double researchBonus
    ) {
        if (colonist == null || colonist.getRole() == null || baseXp <= 0.0 || colonist.getSaturation() <= 0.0) {
            return 0.0;
        }
        colonist.ensureSkillsInitialized();

        double xp = baseXp * (1.0 + (Math.max(0, workBuildingLevel) + Math.max(0, housingLevel)) / 10.0);
        int intelligence = colonist.getSkillLevel(ColonistSkill.INTELLIGENCE);
        xp += xp * (intelligence / 100.0);
        xp *= (1.0 + Math.max(0.0, researchBonus));

        int cap = skillCapForHousingLevel(housingLevel);
        RoleSkillPair pair = jobSkills(colonist.getRole());

        applyChannel(colonist, pair.primary(), xp, 1.0, 0.10, cap);
        applyChannel(colonist, pair.secondary(), xp, 0.50, 0.05, cap);

        return xp;
    }

    /**
     * Awards XP directly to a single skill (e.g., slow daily Intelligence study), respecting cap.
     */
    public static void awardDirectSkillXp(ColonistRecord colonist, ColonistSkill skill, double deltaXp, int housingLevel) {
        if (colonist == null || skill == null || deltaXp == 0.0 || colonist.getSaturation() <= 0.0) {
            return;
        }
        colonist.ensureSkillsInitialized();
        int cap = skillCapForHousingLevel(housingLevel);
        applySkillXpDelta(colonist.getSkill(skill), deltaXp, cap);
    }

    private static void applyChannel(
            ColonistRecord colonist,
            ColonistSkill target,
            double effectiveXp,
            double mainWeight,
            double sideWeight,
            int cap
    ) {
        applySkillXpDelta(colonist.getSkill(target), effectiveXp * mainWeight, cap);
        ColonistSkill comp = target.complementary();
        if (comp != null) {
            applySkillXpDelta(colonist.getSkill(comp), effectiveXp * sideWeight, cap);
        }
        ColonistSkill adv = target.adverse();
        if (adv != null) {
            applySkillXpDelta(colonist.getSkill(adv), -effectiveXp * sideWeight, cap);
        }
    }

    private static void applySkillXpDelta(SkillProgress progress, double deltaXp, int cap) {
        if (progress == null || deltaXp == 0.0) {
            return;
        }
        if (deltaXp < 0.0) {
            progress.setXp(Math.max(0.0, progress.getXp() + deltaXp));
            return;
        }
        if (progress.getLevel() >= cap) {
            progress.setXp(0.0);
            return;
        }
        double xp = progress.getXp() + deltaXp;
        int level = progress.getLevel();
        while (level < cap) {
            double needed = xpNeededForNext(level);
            if (xp + 1e-9 < needed) {
                break;
            }
            xp -= needed;
            level++;
        }
        if (level >= cap) {
            level = cap;
            xp = 0.0;
        }
        progress.setLevel(level);
        progress.setXp(Math.max(0.0, xp));
    }
}
