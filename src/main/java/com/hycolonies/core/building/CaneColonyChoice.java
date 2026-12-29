package com.hycolonies.core.building;

import com.hycolonies.core.ColonySite;

import java.util.Collection;

/** Colony used by the City Cane: a colony bound to the cane, otherwise the nearest colony. */
public final class CaneColonyChoice {
    private CaneColonyChoice() {
    }

    public static ColonySite choose(ColonySite boundToCane, Collection<ColonySite> sites, double x, double z) {
        if (boundToCane != null) {
            return boundToCane;
        }
        ColonySite best = null;
        double bestD = Double.MAX_VALUE;
        if (sites == null) {
            return null;
        }
        for (ColonySite site : sites) {
            if (site == null) {
                continue;
            }
            double dx = site.getX() - x;
            double dz = site.getZ() - z;
            double d = dx * dx + dz * dz;
            if (d < bestD) {
                bestD = d;
                best = site;
            }
        }
        return best;
    }
}
