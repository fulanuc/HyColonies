package com.hycolonies.core.building;

import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.colonist.ColonistSkill;

/**
 * MineColonies-style builder pacing.
 *
 * <p>MineColonies (AbstractEntityAIStructure) waits after every placed block:
 * {@code delay = (int)(BUILD_BLOCK_DELAY * PROGRESS_MULTIPLIER / (placeSpeedLevel / 2 + PROGRESS_MULTIPLIER))}
 * with {@code BUILD_BLOCK_DELAY = 15} ticks and {@code PROGRESS_MULTIPLIER = 10}; the Builder's place
 * speed level is its primary skill, Adaptability (Athletics is the secondary skill, used for breaking).
 * That gives 15 ticks (0.75 s) at skill 0, 10 ticks at 10, 7 at 20, 4 at 50 and 2 at 99.</p>
 *
 * <p>HyColonies keeps the same skill curve but stretches the base delay so that a village Town Hall
 * (about 84-100 blocks) takes roughly 8 in-game days (600 s each) to finish, as expected for a calm
 * colony game. {@code debugBuildSpeedMultiplier} speeds everything up for testing.</p>
 */
public final class BuilderPace {

    public static final int MINECOLONIES_BUILD_BLOCK_DELAY_TICKS = 15;
    public static final int MINECOLONIES_PROGRESS_MULTIPLIER = 10;
    public static final double DEFAULT_SECONDS_PER_BLOCK = 60.0;

    private static volatile double secondsPerBlock = DEFAULT_SECONDS_PER_BLOCK;
    private static volatile boolean skillScaling = true;
    private static volatile double debugMultiplier = 1.0;
    private static volatile boolean nightRequiresLight = false;
    private static volatile int minLightLevel = 6;
    private static volatile double realSecondsPerGameDay = 600.0;

    private BuilderPace() {
    }

    public static void configure(
            double baseSecondsPerBlock,
            boolean useSkillScaling,
            double debugSpeedMultiplier,
            boolean nightNeedsLight,
            int nightMinLight,
            double secondsPerGameDay
    ) {
        secondsPerBlock = baseSecondsPerBlock > 0.0 ? baseSecondsPerBlock : DEFAULT_SECONDS_PER_BLOCK;
        skillScaling = useSkillScaling;
        debugMultiplier = clampMultiplier(debugSpeedMultiplier);
        nightRequiresLight = nightNeedsLight;
        minLightLevel = Math.max(0, Math.min(15, nightMinLight));
        realSecondsPerGameDay = secondsPerGameDay >= 10.0 ? secondsPerGameDay : 600.0;
    }

    public static void resetDefaults() {
        configure(DEFAULT_SECONDS_PER_BLOCK, true, 1.0, false, 6, 600.0);
    }

    public static double clampMultiplier(double m) {
        if (Double.isNaN(m) || m <= 0.0) {
            return 1.0;
        }
        return Math.max(0.01, Math.min(100000.0, m));
    }

    public static double getDebugMultiplier() {
        return debugMultiplier;
    }

    public static void setDebugMultiplier(double m) {
        debugMultiplier = clampMultiplier(m);
    }

    public static double getSecondsPerBlock() {
        return secondsPerBlock;
    }

    public static boolean isSkillScaling() {
        return skillScaling;
    }

    public static boolean isNightRequiresLight() {
        return nightRequiresLight;
    }

    public static int getMinLightLevel() {
        return minLightLevel;
    }

    public static double getRealSecondsPerGameDay() {
        return realSecondsPerGameDay;
    }

    /** MineColonies delay in ticks for a builder with the given place-speed skill. */
    public static int mineColoniesDelayTicks(int placeSpeedLevel) {
        int lvl = Math.max(0, placeSpeedLevel);
        return (int) (MINECOLONIES_BUILD_BLOCK_DELAY_TICKS * (double) MINECOLONIES_PROGRESS_MULTIPLIER
                / (lvl / 2 + MINECOLONIES_PROGRESS_MULTIPLIER));
    }

    /** Skill factor relative to skill 0 (1.0 at skill 0..1, smaller = faster). */
    public static double skillFactor(int skillLevel) {
        if (!skillScaling) {
            return 1.0;
        }
        int lvl = Math.max(0, skillLevel);
        return (double) MINECOLONIES_PROGRESS_MULTIPLIER / (lvl / 2 + MINECOLONIES_PROGRESS_MULTIPLIER);
    }

    public static int placeSkill(ColonistRecord builder) {
        return builder == null ? 0 : builder.getSkillLevel(ColonistSkill.ADAPTABILITY);
    }

    public static int breakSkill(ColonistRecord builder) {
        return builder == null ? 0 : builder.getSkillLevel(ColonistSkill.ATHLETICS);
    }

    /** Real seconds between two placements for this builder (debug multiplier applied). */
    public static double secondsPerPlacement(ColonistRecord builder) {
        return Math.max(0.001, secondsPerBlock * skillFactor(placeSkill(builder)) / debugMultiplier);
    }

    /** Real seconds between two cleared blocks (Athletics, MineColonies' break-speed skill). */
    public static double secondsPerClear(ColonistRecord builder) {
        return Math.max(0.001, secondsPerBlock * skillFactor(breakSkill(builder)) / debugMultiplier);
    }

    /** Blocks a builder places during one full in-game day at the current pace. */
    public static double blocksPerGameDay(ColonistRecord builder) {
        return realSecondsPerGameDay / secondsPerPlacement(builder);
    }

    public static String describe(ColonistRecord builder) {
        return String.format(java.util.Locale.US,
                "base %.1f s/bloco | debug x%.2f | efetivo %.2f s/bloco | %.1f blocos/dia",
                secondsPerBlock, debugMultiplier, secondsPerPlacement(builder), blocksPerGameDay(builder));
    }
}
