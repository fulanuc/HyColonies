package com.hycolonies.core.eventlog;

import java.util.ArrayList;
import java.util.List;

/**
 * Capped, persisted event log of one colony. Oldest entries are dropped when the cap is exceeded.
 */
public class ColonyEventLog {

    public static final int DEFAULT_MAX_ENTRIES = 500;
    public static final int PAGE_SIZE = 10;

    private static volatile int maxEntries = DEFAULT_MAX_ENTRIES;

    private List<ColonyEventEntry> entries = new ArrayList<>();

    public ColonyEventLog() {
    }

    public static void setMaxEntries(int max) {
        maxEntries = Math.max(10, max);
    }

    public static int getMaxEntries() {
        return maxEntries;
    }

    public void ensureInitialized() {
        if (entries == null) {
            entries = new ArrayList<>();
        }
        trim();
    }

    public synchronized void add(ColonyEventEntry entry) {
        ensureInitialized();
        if (entry != null) {
            entries.add(entry);
            trim();
        }
    }

    public void add(long gameDay, ColonyEventCategory category, String message, String actorUuid, String actorName) {
        add(new ColonyEventEntry(gameDay, System.currentTimeMillis(), category, message, actorUuid, actorName));
    }

    private void trim() {
        int max = maxEntries;
        while (entries.size() > max) {
            entries.remove(0);
        }
    }

    public synchronized List<ColonyEventEntry> getEntries() {
        ensureInitialized();
        return new ArrayList<>(entries);
    }

    public synchronized int size() {
        ensureInitialized();
        return entries.size();
    }

    /** Entries of a category (null = all), newest first. */
    public List<ColonyEventEntry> filter(ColonyEventCategory category) {
        List<ColonyEventEntry> all = getEntries();
        List<ColonyEventEntry> out = new ArrayList<>();
        for (int i = all.size() - 1; i >= 0; i--) {
            ColonyEventEntry e = all.get(i);
            if (category == null || e.getCategory() == category) {
                out.add(e);
            }
        }
        return out;
    }

    public static int pageCount(int total, int pageSize) {
        return Math.max(1, (total + pageSize - 1) / pageSize);
    }

    /** Page of filtered entries, newest first; page 1 is the newest. */
    public List<ColonyEventEntry> page(ColonyEventCategory category, int page, int pageSize) {
        List<ColonyEventEntry> filtered = filter(category);
        int pages = pageCount(filtered.size(), pageSize);
        int p = Math.max(1, Math.min(page, pages));
        int from = (p - 1) * pageSize;
        int to = Math.min(filtered.size(), from + pageSize);
        return from >= filtered.size() ? List.of() : new ArrayList<>(filtered.subList(from, to));
    }
}
