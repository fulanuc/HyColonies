package com.hycolonies.core.flag;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Optional;

/**
 * The 16 named colours of the colony identity palette (flag, nameplates, map, borders).
 * Each colour maps to the closest vanilla 0.8.3 wool block, used as the coloured cloth of the
 * colony banner until the art agent supplies dyeable banner blocks.
 */
public enum ColonyColor {
    WHITE("Branco", 0xF2F2F2, "Cloth_Block_Wool_White"),
    LIGHT_GRAY("Cinza Claro", 0xB8BCC2, "Cloth_Block_Wool_Gray_Light"),
    GRAY("Cinza", 0x6E7378, "Cloth_Block_Wool_Gray"),
    BLACK("Preto", 0x23252A, "Cloth_Block_Wool_Black"),
    RED("Vermelho", 0xC8322E, "Cloth_Block_Wool_Red"),
    LIGHT_RED("Vermelho Claro", 0xF08A80, "Cloth_Block_Wool_Red_Light"),
    ORANGE("Laranja", 0xE8862A, "Cloth_Block_Wool_Orange"),
    YELLOW("Amarelo", 0xF2CF3E, "Cloth_Block_Wool_Yellow"),
    LIGHT_GREEN("Verde Claro", 0x8ED35A, "Cloth_Block_Wool_Green_Light"),
    GREEN("Verde", 0x3E8E41, "Cloth_Block_Wool_Green"),
    CYAN("Ciano", 0x2FB5B5, "Cloth_Block_Wool_Cyan"),
    LIGHT_BLUE("Azul Claro", 0x7FC4F0, "Cloth_Block_Wool_Blue_Light"),
    BLUE("Azul", 0x2F55B8, "Cloth_Block_Wool_Blue"),
    PURPLE("Roxo", 0x7B3FB5, "Cloth_Block_Wool_Purple"),
    PINK("Rosa", 0xEE8FC0, "Cloth_Block_Wool_Pink"),
    LIGHT_ORANGE("Laranja Claro", 0xF5B874, "Cloth_Block_Wool_Orange_Light");

    private final String displayName;
    private final int rgb;
    private final String woolBlockId;

    ColonyColor(String displayName, int rgb, String woolBlockId) {
        this.displayName = displayName;
        this.rgb = rgb;
        this.woolBlockId = woolBlockId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getRgb() {
        return rgb;
    }

    public int red() {
        return (rgb >> 16) & 0xFF;
    }

    public int green() {
        return (rgb >> 8) & 0xFF;
    }

    public int blue() {
        return rgb & 0xFF;
    }

    public String hex() {
        return String.format("#%06X", rgb);
    }

    /** Vanilla wool block in this colour (banner cloth placeholder). */
    public String getWoolBlockId() {
        return woolBlockId;
    }

    /** Lower-case id used in commands and asset names, e.g. {@code light_blue}. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    static String normalize(String raw) {
        return Normalizer.normalize(raw.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toUpperCase(Locale.ROOT)
                .replace('-', '_')
                .replace(' ', '_');
    }

    /** Accepts enum names, ids and Portuguese names (with or without accents). */
    public static Optional<ColonyColor> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String key = normalize(raw);
        for (ColonyColor c : values()) {
            if (c.name().equals(key) || normalize(c.displayName).equals(key)) {
                return Optional.of(c);
            }
        }
        return switch (key) {
            case "BRANCO", "WHITE" -> Optional.of(WHITE);
            case "CINZA_CLARO", "LIGHTGRAY", "SILVER", "PRATA" -> Optional.of(LIGHT_GRAY);
            case "CINZA", "GREY" -> Optional.of(GRAY);
            case "PRETO" -> Optional.of(BLACK);
            case "VERMELHO" -> Optional.of(RED);
            case "VERMELHO_CLARO", "LIGHTRED", "SALMON", "SALMAO" -> Optional.of(LIGHT_RED);
            case "LARANJA" -> Optional.of(ORANGE);
            case "AMARELO", "OURO", "GOLD" -> Optional.of(YELLOW);
            case "VERDE_CLARO", "LIGHTGREEN", "LIME", "LIMA" -> Optional.of(LIGHT_GREEN);
            case "VERDE" -> Optional.of(GREEN);
            case "CIANO", "TURQUESA", "TEAL" -> Optional.of(CYAN);
            case "AZUL_CLARO", "LIGHTBLUE", "CEU", "SKY" -> Optional.of(LIGHT_BLUE);
            case "AZUL" -> Optional.of(BLUE);
            case "ROXO", "VIOLETA", "VIOLET" -> Optional.of(PURPLE);
            case "ROSA" -> Optional.of(PINK);
            case "LARANJA_CLARO", "LIGHTORANGE", "PESSEGO", "PEACH" -> Optional.of(LIGHT_ORANGE);
            default -> Optional.empty();
        };
    }

    public static String listNames() {
        StringBuilder sb = new StringBuilder();
        for (ColonyColor c : values()) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(c.id()).append(" (").append(c.getDisplayName()).append(')');
        }
        return sb.toString();
    }
}
