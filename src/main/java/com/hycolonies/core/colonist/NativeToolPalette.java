package com.hycolonies.core.colonist;

import com.hycolonies.core.WorkerRole;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Native Hytale 0.8.3 item ids for the tools colonists request.
 *
 * <p>The ids used by earlier builds ({@code Tool_Hammer}, {@code Tool_Hoe}, {@code Tool_Axe},
 * {@code Tool_Pickaxe}, {@code Tool_Sword}) do not exist in vanilla 0.8.3: every tool item carries a
 * tier suffix, and the woodcutting axe is a "Hatchet" while swords live under {@code Weapon_}.
 * Crude tier is preferred (basic, cheap to craft). {@code ColonistToolIdsTest} checks every id here
 * against {@code src/test/resources/vanilla_item_ids_0.8.3.txt} (3973 vanilla item ids).</p>
 */
public final class NativeToolPalette {

    public static final String BUILDER_HAMMER = "Tool_Hammer_Crude";
    public static final String FARMER_HOE = "Tool_Hoe_Crude";
    /** Hytale's woodcutting axe is the hatchet; {@code Weapon_Axe_*} are combat axes. */
    public static final String LOGGER_HATCHET = "Tool_Hatchet_Crude";
    public static final String MINER_PICKAXE = "Tool_Pickaxe_Crude";
    public static final String GUARD_SWORD = "Weapon_Sword_Crude";

    private static final Map<String, List<String>> FALLBACKS = new LinkedHashMap<>();
    private static final Map<String, String> LEGACY_IDS = new LinkedHashMap<>();

    static {
        FALLBACKS.put(BUILDER_HAMMER, List.of("Tool_Hammer_Iron"));
        FALLBACKS.put(FARMER_HOE, List.of("Tool_Hoe_Copper", "Tool_Hoe_Iron"));
        FALLBACKS.put(LOGGER_HATCHET, List.of("Tool_Hatchet_Wood", "Tool_Hatchet_Copper", "Weapon_Axe_Crude"));
        FALLBACKS.put(MINER_PICKAXE, List.of("Tool_Pickaxe_Wood", "Tool_Pickaxe_Copper", "Tool_Pickaxe_Iron"));
        FALLBACKS.put(GUARD_SWORD, List.of("Weapon_Sword_Wood", "Weapon_Sword_Copper", "Weapon_Sword_Iron"));

        LEGACY_IDS.put("tool_hammer", BUILDER_HAMMER);
        LEGACY_IDS.put("tool_hoe", FARMER_HOE);
        LEGACY_IDS.put("tool_axe", LOGGER_HATCHET);
        LEGACY_IDS.put("tool_pickaxe", MINER_PICKAXE);
        LEGACY_IDS.put("tool_sword", GUARD_SWORD);
    }

    private NativeToolPalette() {
    }

    /** Preferred tool item id for a worker role, or {@code null} if the role needs no tool. */
    public static String defaultToolForRole(WorkerRole role) {
        if (role == null) {
            return null;
        }
        return switch (role) {
            case BUILDER -> BUILDER_HAMMER;
            case FARMER -> FARMER_HOE;
            case LOGGER -> LOGGER_HATCHET;
            case MINER -> MINER_PICKAXE;
            case GUARD -> GUARD_SWORD;
            default -> null;
        };
    }

    /** Same-category alternatives, tried in order if the preferred tool is unavailable. */
    public static List<String> fallbacks(String toolId) {
        return FALLBACKS.getOrDefault(toolId, List.of());
    }

    public static Map<String, List<String>> allFallbacks() {
        return Map.copyOf(FALLBACKS);
    }

    /** Maps the old, non-existent tool ids to the real vanilla ids (saved requests/inventories). */
    public static String migrateLegacyId(String itemId) {
        if (itemId == null) {
            return null;
        }
        String mapped = LEGACY_IDS.get(itemId.trim().toLowerCase(Locale.ROOT));
        return mapped != null ? mapped : itemId;
    }

    public static Map<String, String> legacyIds() {
        return Map.copyOf(LEGACY_IDS);
    }
}
