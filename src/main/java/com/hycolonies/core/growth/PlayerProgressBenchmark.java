package com.hycolonies.core.growth;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.SiteOriginType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * World-level measure of how far the players' colonies have developed.
 * Uses a (configurable, casual-weighted) percentile so a single hardcore player cannot drag the bar up.
 */
public final class PlayerProgressBenchmark {

    private PlayerProgressBenchmark() {
    }

    public static boolean isPlayerColony(ColonySite site) {
        return site != null && site.getOriginType() == SiteOriginType.PLAYER_COLONY;
    }

    /** NPC city: native villages and abandoned ruins (including ruins revived by the simulation). */
    public static boolean isNpcCity(ColonySite site) {
        return site != null && site.getOriginType() != SiteOriginType.PLAYER_COLONY;
    }

    public static double compute(ColonyWorldRegistry registry, NpcGrowthSettings settings) {
        List<Double> scores = new ArrayList<>();
        for (ColonySite site : registry.getSites()) {
            if (isPlayerColony(site)) {
                scores.add(ColonyDevelopmentIndex.score(site));
            }
        }
        if (scores.isEmpty()) {
            return settings.noPlayerBaseline;
        }
        Collections.sort(scores);
        return percentile(scores, settings.benchmarkPercentile);
    }

    static double percentile(List<Double> sorted, double p) {
        if (sorted.size() == 1) {
            return sorted.get(0);
        }
        double rank = Math.max(0.0, Math.min(1.0, p)) * (sorted.size() - 1);
        int lo = (int) Math.floor(rank);
        int hi = Math.min(sorted.size() - 1, lo + 1);
        double frac = rank - lo;
        return sorted.get(lo) + (sorted.get(hi) - sorted.get(lo)) * frac;
    }
}
