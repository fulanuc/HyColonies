package com.hycolonies.hytale.permission;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.permission.PermissionService;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.universe.PlayerRef;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Shared helpers for the permission enforcement systems. */
public final class ColonyPermissionLookup {

    private static final Map<UUID, Long> LAST_WARN = new ConcurrentHashMap<>();
    private static final long WARN_INTERVAL_MS = 1500L;

    private ColonyPermissionLookup() {
    }

    /** The enforced player colony whose area contains (x, z), or null. */
    public static ColonySite findEnforcedColonyAt(ColonyWorldRegistry registry, int x, int z) {
        if (registry == null) {
            return null;
        }
        for (ColonySite site : registry.getSites()) {
            if (PermissionService.isEnforced(site) && PermissionService.isInsideColonyArea(site, x, z)) {
                return site;
            }
        }
        return null;
    }

    /** Sends a denial message, throttled so repeated hits do not spam the chat. */
    public static void warn(PlayerRef playerRef, String reason) {
        if (playerRef == null) {
            return;
        }
        long now = System.currentTimeMillis();
        Long last = LAST_WARN.get(playerRef.getUuid());
        if (last != null && now - last < WARN_INTERVAL_MS) {
            return;
        }
        LAST_WARN.put(playerRef.getUuid(), now);
        playerRef.sendMessage(Message.raw("[HyColonies] " + reason));
    }
}
