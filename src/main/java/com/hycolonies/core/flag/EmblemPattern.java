package com.hycolonies.core.flag;

import java.util.Locale;
import java.util.Optional;

/**
 * Emblem patterns available for colony flags. Patterns are data: each one names the art assets
 * (banner texture, map icon, UI icon) that the art agent supplies under {@code src/main/resources}.
 * Until those exist, the ids are stable placeholders (see docs/art/FLAG_ASSETS.md).
 */
public enum EmblemPattern {
    PLAIN("Liso", "Sem desenho, apenas a cor primaria"),
    STRIPES_V("Listras Verticais", "Tres listras verticais"),
    STRIPES_H("Listras Horizontais", "Tres faixas horizontais"),
    CROSS("Cruz", "Cruz reta centralizada"),
    SALTIRE("Aspa", "Cruz diagonal em X"),
    CHEVRON("Chevron", "Faixa em V apontando para cima"),
    BORDER("Bordadura", "Moldura na cor secundaria"),
    CIRCLE("Circulo", "Disco central"),
    DIAMOND("Losango", "Losango central"),
    TRIANGLE("Triangulo", "Triangulo partido ao meio"),
    SUN("Sol", "Sol estilizado"),
    TREE("Arvore", "Arvore estilizada (vilas Kweebec)"),
    STAR("Estrela", "Estrela de cinco pontas"),
    CRESCENT("Lua", "Lua crescente"),
    TOWER("Torre", "Torre de castelo"),
    WHEAT("Trigo", "Espiga de trigo");

    private final String displayName;
    private final String description;

    EmblemPattern(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Placeholder banner texture path (relative to Common/), e.g. Blocks/HyColonies/Banners/HyColonies_Banner_cross.png. */
    public String bannerTextureId() {
        return "Blocks/HyColonies/Banners/HyColonies_Banner_" + id() + ".png";
    }

    /** Placeholder world-map marker icon file name, e.g. HyColonies_Colony_cross.png. */
    public String mapIconId() {
        return "HyColonies_Colony_" + id() + ".png";
    }

    /** Placeholder UI icon path (relative to Common/UI/Custom/), e.g. Pages/Flags/Emblem_cross.png. */
    public String uiIconId() {
        return "Pages/Flags/Emblem_" + id() + ".png";
    }

    public static Optional<EmblemPattern> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String key = ColonyColor.normalize(raw);
        for (EmblemPattern p : values()) {
            if (p.name().equals(key) || ColonyColor.normalize(p.displayName).equals(key)) {
                return Optional.of(p);
            }
        }
        return switch (key) {
            case "LISO", "SOLIDO", "SOLID", "NONE", "NENHUM" -> Optional.of(PLAIN);
            case "LISTRAS_VERTICAIS", "VERTICAL", "STRIPES", "LISTRAS" -> Optional.of(STRIPES_V);
            case "LISTRAS_HORIZONTAIS", "HORIZONTAL", "FAIXAS", "BANDS" -> Optional.of(STRIPES_H);
            case "CRUZ" -> Optional.of(CROSS);
            case "ASPA", "X" -> Optional.of(SALTIRE);
            case "BORDADURA", "MOLDURA", "BORDA" -> Optional.of(BORDER);
            case "CIRCULO", "DISCO", "ROUND" -> Optional.of(CIRCLE);
            case "LOSANGO" -> Optional.of(DIAMOND);
            case "TRIANGULO" -> Optional.of(TRIANGLE);
            case "SOL" -> Optional.of(SUN);
            case "ARVORE" -> Optional.of(TREE);
            case "ESTRELA" -> Optional.of(STAR);
            case "LUA", "CRESCENTE", "MOON" -> Optional.of(CRESCENT);
            case "TORRE", "CASTELO" -> Optional.of(TOWER);
            case "TRIGO" -> Optional.of(WHEAT);
            default -> Optional.empty();
        };
    }

    public static String listNames() {
        StringBuilder sb = new StringBuilder();
        for (EmblemPattern p : values()) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(p.id()).append(" (").append(p.getDisplayName()).append(')');
        }
        return sb.toString();
    }
}
