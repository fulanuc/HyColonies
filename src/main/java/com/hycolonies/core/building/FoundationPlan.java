package com.hycolonies.core.building;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure planning for the foundation under a building and the entrance steps.
 * A column is filled from just below the floor down to the first solid block, at most {@link #MAX_DEPTH} blocks.
 * Entrance steps descend one block per cell outward from the door; stair FACE is the climb direction (toward the door).
 */
public final class FoundationPlan {

    public static final int MAX_DEPTH = 12;

    private FoundationPlan() {
    }

    /**
     * @param baseY floor layer (blueprint dy 0)
     * @param solidTopY highest solid block below the floor in this column, or {@link Integer#MIN_VALUE} if none within range
     * @return y coordinates to fill, from baseY-1 downward
     */
    public static List<Integer> fillYs(int baseY, int solidTopY) {
        List<Integer> out = new ArrayList<>();
        for (int y = baseY - 1; y >= baseY - MAX_DEPTH; y--) {
            if (solidTopY != Integer.MIN_VALUE && y <= solidTopY) {
                break;
            }
            out.add(y);
        }
        return out;
    }

    /** One entrance step: cell offset outward from the door (1 = just outside) and the y of the stair block. */
    public record Step(int outward, int y) {
    }

    /**
     * Steps from the door down to the ground in front.
     * The first step is level with the floor (y = baseY) so walking out of the door is flat onto the stair,
     * then each further cell is one block lower. Stops when the terrain already reaches the step.
     *
     * @param groundTopAtOutward groundTopAtOutward[i] is the solid top of the cell i+1 blocks outside the door,
     *                           or Integer.MIN_VALUE if none within range
     */
    public static List<Step> entranceSteps(int baseY, int[] groundTopAtOutward) {
        List<Step> out = new ArrayList<>();
        if (groundTopAtOutward == null) {
            return out;
        }
        for (int step = 1; step <= Math.min(MAX_DEPTH, groundTopAtOutward.length); step++) {
            int stepY = baseY - (step - 1);
            int groundTop = groundTopAtOutward[step - 1];
            if (groundTop != Integer.MIN_VALUE && groundTop >= stepY) {
                break;
            }
            out.add(new Step(step, stepY));
            if (groundTop != Integer.MIN_VALUE && groundTop >= stepY - 1) {
                break;
            }
        }
        return out;
    }
}
