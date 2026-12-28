package com.hycolonies.core.colonist;

import java.util.Objects;

/**
 * Persistent level and XP progress for one {@link ColonistSkill}.
 */
public class SkillProgress {

    private int level;
    private double xp;

    public SkillProgress() {
        this(ColonistProgression.MIN_LEVEL, 0.0);
    }

    public SkillProgress(int level, double xp) {
        this.level = clampLevel(level);
        this.xp = Math.max(0.0, xp);
    }

    public int getLevel() {
        return level;
    }

    public void setLevel(int level) {
        this.level = clampLevel(level);
    }

    public double getXp() {
        return xp;
    }

    public void setXp(double xp) {
        this.xp = Math.max(0.0, xp);
    }

    public void normalize() {
        this.level = clampLevel(this.level);
        if (Double.isNaN(this.xp) || Double.isInfinite(this.xp) || this.xp < 0.0) {
            this.xp = 0.0;
        }
    }

    public SkillProgress copy() {
        return new SkillProgress(level, xp);
    }

    private static int clampLevel(int value) {
        return Math.max(ColonistProgression.MIN_LEVEL, Math.min(ColonistProgression.MAX_LEVEL, value));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SkillProgress that)) return false;
        return level == that.level && Double.compare(that.xp, xp) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(level, xp);
    }

    @Override
    public String toString() {
        return "Lv" + level + " (" + String.format(java.util.Locale.US, "%.1f", xp) + " xp)";
    }
}
