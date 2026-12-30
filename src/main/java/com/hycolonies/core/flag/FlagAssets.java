package com.hycolonies.core.flag;

/**
 * Names of the pre-tinted flag assets generated at build time by tools/gen_flag_assets.py.
 *
 * <p>Hytale 0.8.3 has no per-instance two-colour tint: the block "Tint" field belongs to the
 * block type asset and multiplies by a single colour, and the world-map marker TintComponent
 * is a single multiply as well. Baking every (pattern, primary, secondary) combination produced
 * thousands of PNGs and made the client asset sync time out, so the packaged fallback is lean:
 * one solid banner texture and block state per colony colour, one colony map marker, and the
 * 16 emblem masks. Per-combination emblems are left to a later runtime pack, which can call
 * {@link ColonyBannerTextureComposer}.</p>
 *
 * <p>Combination key: pattern_primary_secondary, e.g. tree_green_yellow.</p>
 */
public final class FlagAssets {

    public static final String BANNER_BLOCK_ID = "HyColonies_Colony_Banner";
    public static final String GUARD_POST_MARKER_ICON = "HyColonies_Map_guard_post.png";

    private FlagAssets() {
    }

    public static String comboKey(EmblemPattern pattern, ColonyColor primary, ColonyColor secondary) {
        EmblemPattern p = pattern == null ? EmblemPattern.PLAIN : pattern;
        ColonyColor pri = primary == null ? ColonyColor.WHITE : primary;
        ColonyColor sec = secondary == null ? ColonyColor.WHITE : secondary;
        return p.id() + "_" + pri.id() + "_" + sec.id();
    }

    public static String comboKey(ColonyFlag flag) {
        if (flag == null) {
            return comboKey(EmblemPattern.PLAIN, ColonyColor.WHITE, ColonyColor.WHITE);
        }
        return comboKey(flag.getPattern(), flag.getPrimary(), flag.getSecondary());
    }

    /**
     * Block state name of the colony banner for this flag: the colony colour id with every
     * underscore-separated word capitalised (light_blue -> Light_Blue), because the asset store
     * warns on keys that are not capitalised. One state per colour, not per emblem combination.
     */
    public static String bannerState(ColonyFlag flag) {
        ColonyColor color = flag == null ? ColonyColor.WHITE : flag.getColor();
        String key = color.id();
        StringBuilder sb = new StringBuilder(key.length());
        boolean cap = true;
        for (int i = 0; i < key.length(); i++) {
            char c = key.charAt(i);
            if (c == '_') {
                cap = true;
                sb.append(c);
            } else {
                sb.append(cap ? Character.toUpperCase(c) : c);
                cap = false;
            }
        }
        return sb.toString();
    }

    /**
     * Runtime block id of a state of the colony banner. In 0.8.3 state blocks are registered as
     * *BlockId_State (StateData.generateBlockKey).
     */
    public static String bannerStateBlockId(ColonyFlag flag) {
        return "*" + BANNER_BLOCK_ID + "_State_Definitions_" + bannerState(flag);
    }

    /** Single colony-centre world-map marker (24 px pin). Not varied per flag combination. */
    public static String colonyMarkerIcon(ColonyFlag flag) {
        return "HyColonies_Colony.png";
    }

    /** Untinted mask marker for a pattern, used only if the pre-tinted file is unavailable. */
    public static String colonyMarkerMaskIcon(EmblemPattern pattern) {
        return "HyColonies_Colony_" + (pattern == null ? EmblemPattern.PLAIN : pattern).id() + ".png";
    }

    /** Untinted emblem mask for the "Planta da cidade" flag card, relative to Common/UI/Custom/Pages. */
    public static String uiEmblemPath(ColonyFlag flag) {
        EmblemPattern p = flag == null || flag.getPattern() == null ? EmblemPattern.PLAIN : flag.getPattern();
        return "Flags/emblem_" + p.id() + "_32.png";
    }

    /** Solid banner texture for the colony colour, relative to Common/. */
    public static String bannerTexturePath(ColonyFlag flag) {
        ColonyColor color = flag == null ? ColonyColor.WHITE : flag.getColor();
        return "Blocks/HyColonies/Banners/HyColonies_Banner_" + color.id() + ".png";
    }

    /** Custom world-map icon for a building type (24 px pin), or null when there is none. */
    public static String buildingMarkerIcon(com.hycolonies.core.building.BuildingType type) {
        if (type == null) {
            return null;
        }
        return switch (type) {
            case TOWN_HALL -> "HyColonies_Map_town_hall.png";
            case HOUSE -> "HyColonies_Map_house.png";
            case BUILDER_HUT -> "HyColonies_Map_builder_hut.png";
            case FARM -> "HyColonies_Map_farm.png";
            case LUMBER_CAMP -> "HyColonies_Map_lumberjack.png";
            case WAREHOUSE -> "HyColonies_Map_warehouse.png";
            case COURIER_HUT -> "HyColonies_Map_courier_hut.png";
            case TAVERN -> "HyColonies_Map_tavern.png";
        };
    }

    /** Relative luminance (0..255) used for nameplate readability. */
    public static double luminance(ColonyColor c) {
        return 0.299 * c.red() + 0.587 * c.green() + 0.114 * c.blue();
    }

    /**
     * Nameplate text colour: the colony colour, lightened when it is too dark to read
     * (luminance below 60, e.g. black #23252A), blended 55% toward #A0A8B4.
     */
    public static int readableTextRgb(ColonyColor c) {
        if (luminance(c) >= 60) {
            return c.getRgb();
        }
        double t = 0.55;
        int r = (int) Math.round(c.red() + (0xA0 - c.red()) * t);
        int g = (int) Math.round(c.green() + (0xA8 - c.green()) * t);
        int b = (int) Math.round(c.blue() + (0xB4 - c.blue()) * t);
        return (r << 16) | (g << 8) | b;
    }
}
