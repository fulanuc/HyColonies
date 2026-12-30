package com.hycolonies.core.colonist;

import com.hycolonies.core.DeterministicRandom;
import com.hycolonies.core.WorkerRole;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Deterministic human skin for one colonist. Pure logic: the same colonist id always yields the
 * same cosmetic ids, and the profession only changes clothing slots.
 *
 * <p>Ids use the vanilla skin format {@code Part.Color} checked by {@code CosmeticsModule.validateSkin}.
 * Face, ears and mouth are bare ids. Haircuts are limited to styles that do not require a generic
 * haircut, so profession hats (HalfCovering / FullyCovering) stay valid.</p>
 */
public final class ColonistSkin {

    public static final String MODEL_ID = "Player";

    private static final String[] BODIES = {"Default", "Muscular"};
    private static final String[] SKIN_TONES = {"01", "02", "04", "05", "06", "08", "10", "12", "14", "16"};
    private static final String[] FACES = {
            "Face_Neutral", "Face_Neutral_Freckles", "Face_Sunken", "Face_Tired_Eyes",
            "Face_Stubble", "Face_Scar", "Face_Aged", "Face_Almond_Eyes"
    };
    private static final String[] EYES = {"Medium_Eyes", "Plain_Eyes", "Almond_Eyes", "Large_Eyes"};
    private static final String[] EYE_COLORS = {"BrownDark", "Brown", "BrownLight", "Honey", "Blue", "Green", "Grey"};
    private static final String[] MOUTHS = {"Mouth_Default", "Mouth_Thin", "Mouth_Soft_Smile", "Mouth_Smirk"};
    private static final String[] HAIRCUTS = {"BobCut", "BuzzCut", "Windswept", "Emo", "Balding", "CurlyShort", "WavyShort", "GenericShort"};
    private static final String[] HAIR_COLORS = {"Black", "BrownDark", "Brown", "BrownLight", "Blond", "Copper", "RedDark", "BlondSand"};
    private static final String[] BEARDS = {"Medium", "Goatee", "Moustache", "Trimmed", "Short_Trimmed", "Chin_Curtain"};
    private static final String[] BROWS = {"Medium", "Thin", "Thick", "Bushy"};
    private static final String[] TUNIC_COLORS = {"Brown", "Red", "Green", "Blue", "Orange", "Black"};
    private static final String[] LEATHER_COLORS = {"Brown", "BrownDark", "Black", "Orange_Tan"};

    private ColonistSkin() {
    }

    public static long seedOf(String colonistId) {
        return DeterministicRandom.mix64(fnv(colonistId == null ? "" : colonistId));
    }

    /** Slot -> cosmetic id. Profession clothing is applied on top of the identity slots. */
    public static Map<String, String> choose(String colonistId, WorkerRole role) {
        long seed = seedOf(colonistId);
        Map<String, String> skin = new LinkedHashMap<>();
        String tone = pick(seed, 1, SKIN_TONES);
        skin.put("bodyCharacteristic", pick(seed, 2, BODIES) + "." + tone);
        skin.put("underwear", "Boxer." + pick(seed, 3, new String[]{"White", "Grey", "Black", "Blue"}));
        skin.put("face", pick(seed, 4, FACES));
        skin.put("ears", "Default");
        skin.put("mouth", pick(seed, 5, MOUTHS));
        skin.put("eyes", pick(seed, 6, EYES) + "." + pick(seed, 7, EYE_COLORS));
        String hairColor = pick(seed, 8, HAIR_COLORS);
        skin.put("haircut", pick(seed, 9, HAIRCUTS) + "." + hairColor);
        skin.put("eyebrows", pick(seed, 10, BROWS) + "." + hairColor);
        if (DeterministicRandom.boundedInt(DeterministicRandom.mix64(seed + 11), 3) == 0) {
            skin.put("facialHair", pick(seed, 12, BEARDS) + "." + hairColor);
        }
        applyProfession(skin, seed, role);
        return skin;
    }

    public static void applyProfession(Map<String, String> skin, long seed, WorkerRole role) {
        skin.remove("headAccessory");
        skin.remove("gloves");
        WorkerRole job = role == null ? WorkerRole.LOGGER : role;
        String tunic = pick(seed, 20, TUNIC_COLORS);
        String leather = pick(seed, 21, LEATHER_COLORS);
        switch (job) {
            case BUILDER -> {
                skin.put("headAccessory", "Hard_Hat.Yellow");
                skin.put("overtop", "Tunic_Villager." + tunic);
                skin.put("undertop", "FarmerTop." + tunic);
                skin.put("pants", "LeatherPants." + leather);
                skin.put("shoes", "LeatherBoots." + leather);
            }
            case FARMER -> {
                skin.put("headAccessory", "StrawHat." + pick(seed, 22, new String[]{"Yellow", "Cream", "Brown"}));
                skin.put("undertop", "FarmerTop." + tunic);
                skin.put("overtop", "FarmerVest." + tunic);
                skin.put("pants", "LeatherPants." + leather);
                skin.put("shoes", "LeatherBoots." + leather);
            }
            case MINER -> {
                skin.put("headAccessory", "Battleworn_Helm.Grey");
                skin.put("overtop", "Battleworn_Tunic." + tunic);
                skin.put("pants", "LeatherPants." + leather);
                skin.put("gloves", "MiningGloves.Brown");
                skin.put("shoes", "MinerBoots." + leather);
            }
            case COURIER, MERCHANT -> {
                // Merchant parts use Colored_Cotton, which has neither BrownDark nor Orange_Tan.
                String merchant = switch (leather) {
                    case "BrownDark" -> "Brown";
                    case "Orange_Tan" -> "Orange";
                    default -> leather;
                };
                skin.put("headAccessory", "Merchant_Beret." + pick(seed, 23, new String[]{"Brown", "Red", "Blue", "Green"}));
                skin.put("overtop", "Merchant_Tunic." + tunic);
                skin.put("pants", "Merchant_Pants." + merchant);
                skin.put("shoes", "Merchant_Boots." + merchant);
            }
            default -> {
                String[] tops = {"Tunic_Villager", "Tunic_Long", "LeatherVest"};
                skin.put("overtop", pick(seed, 24, tops) + "." + tunic);
                skin.put("pants", "LeatherPants." + leather);
                skin.put("shoes", "LeatherBoots." + leather);
                if (DeterministicRandom.boundedInt(DeterministicRandom.mix64(seed + 25), 4) == 0) {
                    skin.put("headAccessory", "LeatherCap." + leather + ".Default");
                }
            }
        }
    }

    private static String pick(long seed, int salt, String[] values) {
        long h = DeterministicRandom.mix64(seed + salt * 0x9E3779B97F4A7C15L);
        return values[DeterministicRandom.boundedInt(h, values.length)];
    }

    private static long fnv(String s) {
        long h = 0xcbf29ce484222325L;
        for (int i = 0; i < s.length(); i++) {
            h ^= s.charAt(i);
            h *= 0x100000001b3L;
        }
        return h;
    }
}
