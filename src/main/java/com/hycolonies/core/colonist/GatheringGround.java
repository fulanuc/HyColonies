package com.hycolonies.core.colonist;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.building.ColonyBuilding;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Validates night gathering spots around the Town Hall campfire. */
public final class GatheringGround {

    public interface Probe {
        String blockId(int x, int y, int z);
        boolean fluid(int x, int y, int z);
    }

    private GatheringGround() {
    }

    public static boolean isAir(String id) {
        return id == null || id.isBlank() || "Empty".equalsIgnoreCase(id) || "Air".equalsIgnoreCase(id);
    }

    public static boolean isFenceOrSolid(String id) {
        if (isAir(id)) {
            return false;
        }
        String low = id.toLowerCase(Locale.ROOT);
        if (low.contains("fence") || low.contains("wall") || low.contains("gate")) {
            return true;
        }
        return !low.startsWith("plant_") && !low.contains("flower") && !low.contains("carpet");
    }

    public static boolean validSpot(Probe probe, ColonySite site, int fireX, int fireY, int fireZ, double x, double y, double z) {
        if (probe == null) {
            return false;
        }
        int ix = (int) Math.floor(x);
        int iz = (int) Math.floor(z);
        int iy = (int) Math.floor(y);
        String ground = probe.blockId(ix, iy - 1, iz);
        if (isAir(ground) || probe.fluid(ix, iy - 1, iz) || probe.fluid(ix, iy, iz)) {
            return false;
        }
        String feet = probe.blockId(ix, iy, iz);
        String head = probe.blockId(ix, iy + 1, iz);
        if (!isAir(feet) || !isAir(head)) {
            return false;
        }
        if (blockedBetween(probe, fireX, fireY, fireZ, ix, iy, iz)) {
            return false;
        }
        if (Math.abs(iy - fireY) > 1) {
            return false;
        }
        return onTownHallTerrace(site, ix, iz);
    }

    static boolean blockedBetween(Probe probe, int fireX, int fireY, int fireZ, int x, int y, int z) {
        int steps = Math.max(Math.abs(x - fireX), Math.abs(z - fireZ));
        for (int i = 1; i < steps; i++) {
            int sx = fireX + (int) Math.round((x - fireX) * (i / (double) steps));
            int sz = fireZ + (int) Math.round((z - fireZ) * (i / (double) steps));
            if (sx == x && sz == z) {
                continue;
            }
            String at = probe.blockId(sx, y, sz);
            String above = probe.blockId(sx, y + 1, sz);
            if (isFenceOrSolid(at) || isFenceOrSolid(above)) {
                return true;
            }
        }
        return false;
    }

    public static boolean onTownHallTerrace(ColonySite site, int x, int z) {
        if (site == null) {
            return false;
        }
        var th = site.findTownHall();
        if (th.isEmpty()) {
            return false;
        }
        ColonyBuilding hall = th.get();
        var f = hall.getFootprint();
        int margin = 2;
        boolean near = x >= f.minX() - margin && x <= f.maxX() + margin && z >= f.minZ() - margin && z <= f.maxZ() + margin;
        if (!near) {
            return false;
        }
        // Not inside another building.
        for (ColonyBuilding b : site.getBuildings()) {
            if (b == null || b == hall || b.getLevel() <= 0) {
                continue;
            }
            var o = b.getFootprint();
            if (x >= o.minX() && x <= o.maxX() && z >= o.minZ() && z <= o.maxZ()) {
                return false;
            }
        }
        return true;
    }

    public static List<double[]> fallbackSpots(Probe probe, ColonySite site, int fireY) {
        return fallbackSpots(probe, site, Integer.MIN_VALUE, fireY, Integer.MIN_VALUE);
    }

    public static List<double[]> fallbackSpots(Probe probe, ColonySite site, int fireX, int fireY, int fireZ) {
        List<double[]> out = new ArrayList<>();
        if (site == null || site.findTownHall().isEmpty()) {
            return out;
        }
        ColonyBuilding hall = site.findTownHall().get();
        var f = hall.getFootprint();
        // Plaza / front of the Town Hall: just outside the footprint.
        for (int x = f.minX() - 1; x <= f.maxX() + 1; x++) {
            for (int z : new int[]{f.minZ() - 1, f.maxZ() + 1}) {
                addIfStandable(out, probe, x, fireY, z);
            }
        }
        for (int z = f.minZ(); z <= f.maxZ(); z++) {
            for (int x : new int[]{f.minX() - 1, f.maxX() + 1}) {
                addIfStandable(out, probe, x, fireY, z);
            }
        }
        if (!out.isEmpty()) {
            sortNearFire(out, fireX, fireZ);
            return out;
        }
        // Last resort: inside the Town Hall, on the floor, not on furniture.
        for (int x = f.minX() + 1; x <= f.maxX() - 1; x++) {
            for (int z = f.minZ() + 1; z <= f.maxZ() - 1; z++) {
                String feet = probe == null ? "Empty" : probe.blockId(x, fireY, z);
                if (probe != null && (probe.fluid(x, fireY, z) || probe.fluid(x, fireY - 1, z))) {
                    continue;
                }
                if (!isAir(feet)) {
                    continue;
                }
                String ground = probe == null ? "Stone" : probe.blockId(x, fireY - 1, z);
                if (isAir(ground)) {
                    continue;
                }
                out.add(new double[]{x + 0.5, fireY, z + 0.5});
            }
        }
        return out;
    }

    private static void sortNearFire(List<double[]> out, int fireX, int fireZ) {
        if (fireX == Integer.MIN_VALUE) {
            return;
        }
        out.sort((a, b) -> Double.compare(
                (a[0] - (fireX + 0.5)) * (a[0] - (fireX + 0.5)) + (a[2] - (fireZ + 0.5)) * (a[2] - (fireZ + 0.5)),
                (b[0] - (fireX + 0.5)) * (b[0] - (fireX + 0.5)) + (b[2] - (fireZ + 0.5)) * (b[2] - (fireZ + 0.5))));
    }

    private static void addIfStandable(List<double[]> out, Probe probe, int x, int y, int z) {
        if (probe == null) {
            return;
        }
        if (probe.fluid(x, y, z) || probe.fluid(x, y - 1, z)) {
            return;
        }
        if (isAir(probe.blockId(x, y - 1, z))) {
            return;
        }
        if (!isAir(probe.blockId(x, y, z)) || !isAir(probe.blockId(x, y + 1, z))) {
            return;
        }
        out.add(new double[]{x + 0.5, y, z + 0.5});
    }
}
