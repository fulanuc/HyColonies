package com.hycolonies.core.flag;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Maps banner block ids saved by the earlier per-combination build (one block state per
 * pattern x primary x secondary, e.g. {@code *HyColonies_Colony_Banner_State_Definitions_Tree_Green_Yellow})
 * to the lean per-colour state ({@code *HyColonies_Colony_Banner_State_Definitions_Green}).
 * Pure string logic, unit tested.
 */
public final class LegacyBannerStates {

    public static final String STATE_PREFIX = "*" + FlagAssets.BANNER_BLOCK_ID + "_State_Definitions_";

    private LegacyBannerStates() {
    }

    private static String capitalise(String key) {
        StringBuilder sb = new StringBuilder(key.length());
        boolean cap = true;
        for (int i = 0; i < key.length(); i++) {
            char c = key.charAt(i);
            if (c == '_') {
                cap = true;
                sb.append(c);
            } else {
                sb.append(cap ? Character.toUpperCase(c) : c);
                cap = false;
            }
        }
        return sb.toString();
    }

    public static String colorStateId(ColonyColor color) {
        return STATE_PREFIX + capitalise(color.id());
    }

    /** True if the id is a state of the colony banner that no longer exists as a colour state. */
    public static boolean isLegacyCombinationId(String id) {
        return remap(id) != null;
    }

    /**
     * Returns the colour-state id that replaces a legacy combination state id, or null if {@code id}
     * is not a legacy combination (current colour states, the base block and unrelated ids return null).
     * The combination key is pattern_primary_secondary; the primary colour becomes the banner colour.
     */
    public static String remap(String id) {
        if (id == null || !id.startsWith(STATE_PREFIX)) {
            return null;
        }
        String state = id.substring(STATE_PREFIX.length()).toLowerCase(Locale.ROOT);
        for (ColonyColor c : ColonyColor.values()) {
            if (state.equals(c.id())) {
                return null; // current colour state
            }
        }
        List<String> patterns = new ArrayList<>();
        for (EmblemPattern p : EmblemPattern.values()) {
            patterns.add(p.id());
        }
        patterns.sort((a, b) -> b.length() - a.length());
        for (String pattern : patterns) {
            if (!state.startsWith(pattern + "_")) {
                continue;
            }
            String rest = state.substring(pattern.length() + 1);
            List<ColonyColor> colors = new ArrayList<>(List.of(ColonyColor.values()));
            colors.sort((a, b) -> b.id().length() - a.id().length());
            for (ColonyColor primary : colors) {
                if (!rest.startsWith(primary.id() + "_")) {
                    continue;
                }
                String sec = rest.substring(primary.id().length() + 1);
                for (ColonyColor secondary : ColonyColor.values()) {
                    if (sec.equals(secondary.id())) {
                        return colorStateId(primary);
                    }
                }
            }
        }
        return null;
    }
}
