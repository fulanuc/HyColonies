package com.hycolonies.core.permission;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.SiteOriginType;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.FootprintBox;

import java.util.UUID;

/**
 * Runtime permission checks and enforcement helpers. Pure logic (no Hytale types) so it is unit-testable.
 *
 * <p>Rules:
 * <ul>
 *   <li>Only player colonies enforce ranks. NPC villages and ruins stay open.</li>
 *   <li>A player colony without a recorded owner (founded before permissions existed, or by the
 *       console) stays open until an owner is assigned with {@code /hycolonies perms set ... --rank OWNER}.</li>
 *   <li>The server console / command blocks (no player UUID) are always allowed.</li>
 *   <li>{@code permissionsEnabled = false} disables every check.</li>
 * </ul>
 */
public final class PermissionService {

    /** Extra blocks around the colony centre / outermost building footprint that count as colony area. */
    public static final int AREA_MARGIN = 16;
    /** Minimum half-size of the colony area around its centre. */
    public static final int MIN_AREA_HALF_SIZE = 48;

    private static volatile boolean enabled = true;

    private PermissionService() {
    }

    public static void setEnabled(boolean value) {
        enabled = value;
    }

    public static boolean isEnabled() {
        return enabled;
    }

    /** Who is acting: a player (uuid + name) or the console. */
    public record Actor(UUID uuid, String name, boolean console) {
        public static Actor player(UUID uuid, String name) {
            return new Actor(uuid, name, false);
        }

        public static Actor server() {
            return new Actor(null, "Servidor", true);
        }

        public String displayName() {
            if (console) {
                return "Servidor";
            }
            return name != null && !name.isBlank() ? name : String.valueOf(uuid);
        }
    }

    public record Decision(boolean allowed, String reason) {
        public static final Decision ALLOW = new Decision(true, "");
    }

    public static boolean isEnforced(ColonySite site) {
        if (!enabled || site == null) {
            return false;
        }
        if (site.getOriginType() != SiteOriginType.PLAYER_COLONY) {
            return false;
        }
        return site.getPermissions().hasOwner();
    }

    public static Decision check(ColonySite site, Actor actor, ColonyAction action) {
        if (!isEnforced(site)) {
            return Decision.ALLOW;
        }
        if (actor == null || actor.console()) {
            return Decision.ALLOW;
        }
        ColonyPermissions perms = site.getPermissions();
        perms.rememberName(actor.uuid(), actor.name());
        if (perms.isAllowed(actor.uuid(), action)) {
            return Decision.ALLOW;
        }
        String rank = perms.rankLabel(perms.rankIdOf(actor.uuid()));
        return new Decision(false, "Você não tem permissão em " + site.getName() + ": "
                + action.getDisplayName() + " (seu cargo: " + rank + ").");
    }

    public static boolean allows(ColonySite site, UUID player, ColonyAction action) {
        return check(site, Actor.player(player, null), action).allowed();
    }

    /** True when guards should treat this player as an enemy of the colony. */
    public static boolean isHostileTo(ColonySite site, UUID player) {
        return isEnforced(site) && player != null && site.getPermissions().isHostile(player);
    }

    /** Colony area: square around the centre, expanded to cover every building footprint plus a margin. */
    public static boolean isInsideColonyArea(ColonySite site, int x, int z) {
        if (site == null) {
            return false;
        }
        int half = MIN_AREA_HALF_SIZE;
        int dx = Math.abs(x - site.getX());
        int dz = Math.abs(z - site.getZ());
        if (dx <= half && dz <= half) {
            return true;
        }
        for (ColonyBuilding b : site.getBuildings()) {
            if (b == null) {
                continue;
            }
            FootprintBox f = b.getFootprint();
            if (x >= f.minX() - AREA_MARGIN && x <= f.maxX() + AREA_MARGIN
                    && z >= f.minZ() - AREA_MARGIN && z <= f.maxZ() + AREA_MARGIN) {
                return true;
            }
        }
        return false;
    }
}
