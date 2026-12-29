package com.hycolonies.hytale.map;

import com.hycolonies.hytale.flag.ColonyBannerService;

/** Holds the banner service created by the plugin so commands can refresh banners after a flag change. */
public final class ColonyIdentityRuntime {
    private static volatile ColonyBannerService banners;
    private static volatile MapFlagCommands commands;

    private ColonyIdentityRuntime() {
    }

    public static void set(ColonyBannerService b, MapFlagCommands c) {
        banners = b;
        commands = c;
    }

    public static ColonyBannerService banners() {
        return banners;
    }

    public static MapFlagCommands commands() {
        return commands;
    }
}
