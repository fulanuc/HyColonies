package com.hycolonies.core.eventlog;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Optional;

/** Categories of the Town Hall event log (Registro de eventos). */
public enum ColonyEventCategory {
    BUILDING("Construcao"),
    COLONIST("Colonos"),
    RAID("Ataques"),
    TRADE("Comercio"),
    REQUEST("Pedidos"),
    WAREHOUSE("Armazem"),
    PERMISSION("Permissoes"),
    GATHERING("Reuniao noturna"),
    GROWTH("Crescimento"),
    SYSTEM("Sistema");

    private final String displayName;

    ColonyEventCategory(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static Optional<ColonyEventCategory> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String key = Normalizer.normalize(raw.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toUpperCase(Locale.ROOT);
        for (ColonyEventCategory c : values()) {
            if (c.name().equals(key) || Normalizer.normalize(c.displayName, Normalizer.Form.NFD)
                    .replaceAll("\\p{M}", "").toUpperCase(Locale.ROOT).equals(key)) {
                return Optional.of(c);
            }
        }
        return switch (key) {
            case "CONSTRUCAO", "BUILDINGS", "OBRA", "OBRAS", "PREDIO", "PREDIOS" -> Optional.of(BUILDING);
            case "COLONOS", "COLONISTS", "CIDADAOS" -> Optional.of(COLONIST);
            case "ATAQUE", "ATAQUES", "RAIDS", "AMEACA", "AMEACAS", "THREAT" -> Optional.of(RAID);
            case "COMERCIO", "CARAVANA", "CARAVANAS", "CARAVAN" -> Optional.of(TRADE);
            case "PEDIDO", "PEDIDOS", "REQUESTS" -> Optional.of(REQUEST);
            case "ARMAZEM" -> Optional.of(WAREHOUSE);
            case "PERMISSAO", "PERMISSOES", "PERMISSIONS", "PERMS" -> Optional.of(PERMISSION);
            case "REUNIAO", "NOITE", "FOGUEIRA", "NIGHT" -> Optional.of(GATHERING);
            case "CRESCIMENTO" -> Optional.of(GROWTH);
            case "SISTEMA" -> Optional.of(SYSTEM);
            default -> Optional.empty();
        };
    }
}
