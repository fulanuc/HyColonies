package com.hycolonies.core.housing;

import com.hycolonies.core.building.BlockFacing;
import com.hycolonies.core.building.BlueprintBlock;
import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.flag.ColonyBannerSpot;
import com.hycolonies.core.movement.BuildingEntrances;
import com.hycolonies.core.ColonySite;

import java.util.ArrayList;
import java.util.List;

/** House nameplate: the blueprint SIGN, or a generated spot beside the door opposite the banner. */
public final class HouseNameplateSpot {

    private HouseNameplateSpot() {
    }

    public record Spot(int x, int y, int z, BlockFacing facing, boolean fromBlueprint) {
    }

    public static Spot spot(ColonyBuilding b) {
        if (b == null || b.getType() == null || !b.getType().isResidential()) {
            return null;
        }
        int level = Math.max(1, b.getLevel() > 0 ? b.getLevel() : b.getTargetLevel());
        BlueprintRegistry reg = BlueprintRegistry.getInstance();
        BuildingBlueprint bp = reg.getBlueprint(b.getType(), b.getVariantId()).orElse(reg.getDefault(b.getType()));
        if (bp == null) {
            return null;
        }
        List<BlueprintBlock> blocks = bp.transformedBlocks(level, b.getRotationSteps(), b.isMirrored());
        for (BlueprintBlock blk : blocks) {
            if (blk.material() == BlueprintMaterial.SIGN) {
                return new Spot(b.getAnchorX() + blk.dx(), b.getAnchorY() + blk.dy(), b.getAnchorZ() + blk.dz(),
                        blk.facing(), true);
            }
        }
        int[] outside = BuildingEntrances.entranceOutside(b);
        int doorX = outside[0] - b.getAnchorX();
        int doorZ = outside[2] - b.getAnchorZ();
        int fx = Integer.signum(doorX);
        int fz = Integer.signum(doorZ);
        if (fx == 0 && fz == 0) {
            fz = 1;
        }
        if (fx != 0) {
            fz = 0;
        }
        int lx = fz != 0 ? 1 : 0;
        int lz = fx != 0 ? 1 : 0;
        int axisLat = fx != 0 ? doorZ : doorX;
        int[] banner = ColonyBannerSpot.spot(b);
        int bannerLat = fx != 0 ? banner[2] - b.getAnchorZ() : banner[0] - b.getAnchorX();
        int side = bannerLat >= axisLat ? -1 : 1;
        // 1 block from the jamb: jamb is beside the door, so 2 blocks from the door center.
        int lat = axisLat + side * 2;
        int dx = fx != 0 ? doorX : lat;
        int dz = fx != 0 ? lat : doorZ;
        BlockFacing face = fx > 0 ? BlockFacing.EAST : fx < 0 ? BlockFacing.WEST : fz < 0 ? BlockFacing.NORTH : BlockFacing.SOUTH;
        return new Spot(b.getAnchorX() + dx, b.getAnchorY() + 2, b.getAnchorZ() + dz, face, false);
    }

    public static String text(ColonySite site, ColonyBuilding house) {
        List<String> names = new ArrayList<>();
        for (String id : HousingRegistry.residentsOf(site, house)) {
            site.findColonist(id).map(ColonistRecord::getName).ifPresent(names::add);
        }
        int cap = HousingRegistry.capacity(house);
        String who = names.isEmpty() ? "nenhum" : String.join(", ", names);
        return "Casa " + house.getId() + " — Moradores (" + names.size() + "/" + cap + "): " + who;
    }
}
