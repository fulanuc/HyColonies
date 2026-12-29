package com.hycolonies.core.permission;

import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * A named rank inside one colony, holding the set of allowed {@link ColonyAction}s.
 * The five built-in ranks (OWNER, OFFICER, FRIEND, NEUTRAL, HOSTILE) cannot be deleted;
 * colonies may add custom ranks.
 */
public class ColonyRank {

    public static final String OWNER = "OWNER";
    public static final String OFFICER = "OFFICER";
    public static final String FRIEND = "FRIEND";
    public static final String NEUTRAL = "NEUTRAL";
    public static final String HOSTILE = "HOSTILE";

    private String id;
    private String displayName;
    private boolean builtIn;
    private boolean hostile;
    private Set<String> allowedActions = new LinkedHashSet<>();

    public ColonyRank() {
    }

    public ColonyRank(String id, String displayName, boolean builtIn, boolean hostile, Set<ColonyAction> actions) {
        this.id = normalizeId(id);
        this.displayName = displayName;
        this.builtIn = builtIn;
        this.hostile = hostile;
        this.allowedActions = new LinkedHashSet<>();
        if (actions != null) {
            for (ColonyAction a : actions) {
                allowedActions.add(a.name());
            }
        }
    }

    public void ensureInitialized() {
        if (allowedActions == null) {
            allowedActions = new LinkedHashSet<>();
        }
        if (id != null) {
            id = normalizeId(id);
        }
    }

    public static String normalizeId(String raw) {
        return raw == null ? null : raw.trim().toUpperCase(Locale.ROOT).replace(' ', '_');
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName != null ? displayName : id;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public boolean isBuiltIn() {
        return builtIn;
    }

    public boolean isHostile() {
        return hostile;
    }

    public void setHostile(boolean hostile) {
        this.hostile = hostile;
    }

    public boolean isAllowed(ColonyAction action) {
        ensureInitialized();
        return action != null && allowedActions.contains(action.name());
    }

    public void setAllowed(ColonyAction action, boolean allow) {
        ensureInitialized();
        if (action == null) {
            return;
        }
        if (allow) {
            allowedActions.add(action.name());
        } else {
            allowedActions.remove(action.name());
        }
    }

    public Set<ColonyAction> getAllowedActions() {
        ensureInitialized();
        EnumSet<ColonyAction> out = EnumSet.noneOf(ColonyAction.class);
        for (String s : allowedActions) {
            try {
                out.add(ColonyAction.valueOf(s));
            } catch (IllegalArgumentException ignored) {
                // Unknown action from a newer version: ignore.
            }
        }
        return out;
    }

    public ColonyRank copy() {
        ColonyRank c = new ColonyRank();
        c.id = id;
        c.displayName = displayName;
        c.builtIn = builtIn;
        c.hostile = hostile;
        c.allowedActions = new LinkedHashSet<>(allowedActions == null ? Set.of() : allowedActions);
        return c;
    }
}
