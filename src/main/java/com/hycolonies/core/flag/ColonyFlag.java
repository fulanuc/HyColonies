package com.hycolonies.core.flag;

import java.util.Objects;

/**
 * Persisted colony identity: a colony colour plus an emblem (pattern, primary and secondary colour).
 * Stored on {@link com.hycolonies.core.ColonySite} as ids so unknown/legacy values degrade gracefully.
 */
public class ColonyFlag {

    private String color;
    private String pattern;
    private String primary;
    private String secondary;
    /** True once a player changed the flag; NPC defaults are recomputed only while false. */
    private boolean customized;

    public ColonyFlag() {
    }

    public ColonyFlag(ColonyColor color, EmblemPattern pattern, ColonyColor primary, ColonyColor secondary) {
        this.color = color.name();
        this.pattern = pattern.name();
        this.primary = primary.name();
        this.secondary = secondary.name();
    }

    public ColonyColor getColor() {
        return ColonyColor.parse(color).orElse(ColonyColor.WHITE);
    }

    public EmblemPattern getPattern() {
        return EmblemPattern.parse(pattern).orElse(EmblemPattern.PLAIN);
    }

    public ColonyColor getPrimary() {
        return ColonyColor.parse(primary).orElse(getColor());
    }

    public ColonyColor getSecondary() {
        return ColonyColor.parse(secondary).orElse(ColonyColor.WHITE);
    }

    public boolean isCustomized() {
        return customized;
    }

    public void setCustomized(boolean customized) {
        this.customized = customized;
    }

    public void setColor(ColonyColor c) {
        this.color = Objects.requireNonNull(c).name();
    }

    public void setEmblem(EmblemPattern p, ColonyColor primary, ColonyColor secondary) {
        this.pattern = Objects.requireNonNull(p).name();
        this.primary = Objects.requireNonNull(primary).name();
        this.secondary = Objects.requireNonNull(secondary).name();
    }

    /** Repairs missing or unknown ids after loading. */
    public void ensureInitialized() {
        if (ColonyColor.parse(color).isEmpty()) {
            color = ColonyColor.WHITE.name();
        }
        if (EmblemPattern.parse(pattern).isEmpty()) {
            pattern = EmblemPattern.PLAIN.name();
        }
        if (ColonyColor.parse(primary).isEmpty()) {
            primary = color;
        }
        if (ColonyColor.parse(secondary).isEmpty()) {
            secondary = ColonyColor.WHITE.name();
        }
    }

    public ColonyFlag copy() {
        ColonyFlag f = new ColonyFlag(getColor(), getPattern(), getPrimary(), getSecondary());
        f.customized = customized;
        return f;
    }

    public String describe() {
        return "Cor: " + getColor().getDisplayName() + " (" + getColor().id() + ")"
                + " | Emblema: " + getPattern().getDisplayName() + " (" + getPattern().id() + ")"
                + ", primaria " + getPrimary().getDisplayName() + " (" + getPrimary().id() + ")"
                + ", secundaria " + getSecondary().getDisplayName() + " (" + getSecondary().id() + ")";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ColonyFlag f)) {
            return false;
        }
        return getColor() == f.getColor() && getPattern() == f.getPattern()
                && getPrimary() == f.getPrimary() && getSecondary() == f.getSecondary()
                && customized == f.customized;
    }

    @Override
    public int hashCode() {
        return Objects.hash(getColor(), getPattern(), getPrimary(), getSecondary(), customized);
    }
}
