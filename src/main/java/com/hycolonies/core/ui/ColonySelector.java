package com.hycolonies.core.ui;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.SiteOriginType;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.FootprintBox;
import com.hycolonies.core.permission.PermissionService;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Chooses the colony shown to a particular player. */
public final class ColonySelector {
    private ColonySelector() {
    }

    public static Optional<ColonySite> select(Collection<ColonySite> sites, Double x, Double z, UUID player) {
        List<ColonySite> all = sites.stream().filter(s -> s != null).toList();
        if (all.isEmpty()) return Optional.empty();
        if (x != null && z != null) {
            int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
            // A player standing in a building is in that building's colony, even if colony areas overlap.
            Optional<ColonySite> inBuilding = all.stream()
                    .filter(s -> inBuilding(s, bx, bz))
                    .min(comparator(x, z));
            if (inBuilding.isPresent()) return inBuilding;

            Optional<ColonySite> inside = all.stream()
                    .filter(s -> s.getOriginType() != SiteOriginType.ABANDONED_RUIN || s.getStage().isActiveSettlement())
                    .filter(s -> PermissionService.isInsideColonyArea(s, bx, bz))
                    .min(comparator(x, z));
            if (inside.isPresent()) return inside;

            Optional<ColonySite> ruin = all.stream()
                    .filter(s -> PermissionService.isInsideColonyArea(s, bx, bz))
                    .min(comparator(x, z));
            if (ruin.isPresent()) return ruin;

            // Outside every colony: nearest living settlement, preferring the player's own on a tie.
            return all.stream().min(Comparator
                    .comparingInt((ColonySite s) -> isLiving(s) ? 0 : 1)
                    .thenComparingDouble(s -> distance(s, x, z))
                    .thenComparingInt(s -> owned(s, player) ? 0 : 1));
        }
        return all.stream().filter(s -> owned(s, player)).findFirst()
                .or(() -> all.stream().filter(s -> s.getOriginType() == SiteOriginType.PLAYER_COLONY).findFirst())
                .or(() -> Optional.of(all.get(0)));
    }

    private static boolean isLiving(ColonySite s) {
        return s.getOriginType() != SiteOriginType.ABANDONED_RUIN || (s.getStage() != null && s.getStage().isActiveSettlement());
    }

    private static boolean owned(ColonySite s, UUID player) {
        return player != null && s.getPermissions().isOwner(player);
    }

    private static boolean inBuilding(ColonySite s, int x, int z) {
        for (ColonyBuilding b : s.getBuildings()) {
            FootprintBox f = b == null ? null : b.getFootprint();
            if (f != null && f.containsXZ(x, z)) return true;
        }
        return false;
    }

    private static Comparator<ColonySite> comparator(double x, double z) {
        return Comparator.comparingDouble(s -> distance(s, x, z));
    }

    private static double distance(ColonySite s, double x, double z) {
        double dx = s.getX() + 0.5 - x, dz = s.getZ() + 0.5 - z;
        return dx * dx + dz * dz;
    }

    public static int pageCount(int items, int pageSize) {
        return Math.max(1, (items + pageSize - 1) / pageSize);
    }

    public static int pageOf(int index, int pageSize) {
        return index < 0 ? 0 : index / pageSize;
    }
}
