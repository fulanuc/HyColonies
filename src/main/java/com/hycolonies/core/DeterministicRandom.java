package com.hycolonies.core;

/**
 * Pure SplitMix64 deterministic hashing utilities for reproducible world simulation
 * and ruin revitalization selection.
 */
public final class DeterministicRandom {

    private DeterministicRandom() {
    }

    public static long mix64(long z) {
        z += 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    public static long seedForCoords(long worldSeed, int x, int z, long salt) {
        long h = mix64(worldSeed ^ salt);
        h = mix64(h ^ ((long) x * 0x9E3779B185EBCA87L));
        h = mix64(h ^ ((long) z * 0xC2B2AE3D27D4EB4FL));
        return h;
    }

    public static long seedForEvent(long worldSeed, long day, String key, long salt) {
        long keyHash = key == null ? 0L : fnv1a64(key);
        long h = mix64(worldSeed ^ salt);
        h = mix64(h ^ (day * 0xD6E8FEB86659FD93L));
        h = mix64(h ^ keyHash);
        return h;
    }

    public static double unitDouble(long hash) {
        return (hash >>> 11) * (1.0 / (1L << 53));
    }

    public static int boundedInt(long hash, int bound) {
        if (bound <= 0) {
            throw new IllegalArgumentException("bound must be positive");
        }
        return (int) Long.remainderUnsigned(hash, bound);
    }

    private static long fnv1a64(String text) {
        long hash = 0xCBF29CE484222325L;
        for (int i = 0; i < text.length(); i++) {
            hash ^= text.charAt(i);
            hash *= 0x100000001B3L;
        }
        return hash;
    }
}
