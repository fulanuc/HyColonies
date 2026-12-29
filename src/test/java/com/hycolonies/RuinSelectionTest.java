package com.hycolonies;

import com.hycolonies.core.ColonyWorldRegistry;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RuinSelectionTest {

    @Tag("fast")
    @Test
    void deterministicThirtyPercentConvergenceOverTenThousandRuins() {
        long worldSeed = 20261227L;
        int total = 10_000;
        int selected = 0;

        for (int i = 0; i < total; i++) {
            int x = (i % 100) * 128 - 6400;
            int z = (i / 100) * 128 - 6400;
            boolean first = ColonyWorldRegistry.selectForRevivalDeterministically(worldSeed, x, z, 0.30);
            boolean repeat = ColonyWorldRegistry.selectForRevivalDeterministically(worldSeed, x, z, 0.30);
            assertEquals(first, repeat, "Selection must be deterministic for identical coordinates");
            if (first) {
                selected++;
            }
        }

        double ratio = (double) selected / total;
        System.out.printf("RuinSelectionTest: selected=%d/%d (%.2f%%)%n", selected, total, ratio * 100.0);
        assertTrue(ratio >= 0.285 && ratio <= 0.315, "Expected ~30% convergence, got " + (ratio * 100.0) + "%");
    }
}
