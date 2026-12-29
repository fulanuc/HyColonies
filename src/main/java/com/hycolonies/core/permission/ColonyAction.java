package com.hycolonies.core.permission;

import java.util.Locale;
import java.util.Optional;

/**
 * Actions a player may or may not perform inside a colony, gated per rank (Town Hall permissions).
 * Modelled after the idea of MineColonies' per-rank action flags, reimplemented independently and
 * adapted to HyColonies' own systems (City Cane, Warehouse, requests, Builder orders).
 */
public enum ColonyAction {
    PLACE_BLOCKS("Colocar blocos"),
    BREAK_BLOCKS("Quebrar blocos"),
    OPEN_CONTAINERS("Abrir baus e o Armazem"),
    USE_CITY_CANE("Usar o City Cane / modo construcao"),
    PLACE_BUILDING("Posicionar predios"),
    UPGRADE_BUILDING("Melhorar predios"),
    REPAIR_BUILDING("Reparar predios"),
    DECONSTRUCT_BUILDING("Demolir predios"),
    HIRE_FIRE("Contratar e demitir colonos"),
    MANAGE_REQUESTS("Gerenciar e atender pedidos"),
    MANAGE_PERMISSIONS("Gerenciar permissoes"),
    ACCESS_UI("Abrir as telas da colonia"),
    ATTACK_COLONISTS("Atacar colonos e guardas");

    private final String displayName;

    ColonyAction(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static Optional<ColonyAction> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String key = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        for (ColonyAction a : values()) {
            if (a.name().equals(key)) {
                return Optional.of(a);
            }
        }
        // Friendly aliases
        return switch (key) {
            case "PLACE", "BUILD_BLOCKS" -> Optional.of(PLACE_BLOCKS);
            case "BREAK" -> Optional.of(BREAK_BLOCKS);
            case "WAREHOUSE", "CONTAINERS", "CHESTS" -> Optional.of(OPEN_CONTAINERS);
            case "CANE", "CITY_CANE", "BUILD_MODE" -> Optional.of(USE_CITY_CANE);
            case "PLACE_BUILDINGS", "BUILD" -> Optional.of(PLACE_BUILDING);
            case "UPGRADE" -> Optional.of(UPGRADE_BUILDING);
            case "REPAIR" -> Optional.of(REPAIR_BUILDING);
            case "DECONSTRUCT", "DEMOLISH" -> Optional.of(DECONSTRUCT_BUILDING);
            case "HIRE", "FIRE" -> Optional.of(HIRE_FIRE);
            case "REQUESTS", "FULFILL" -> Optional.of(MANAGE_REQUESTS);
            case "PERMISSIONS", "PERMS" -> Optional.of(MANAGE_PERMISSIONS);
            case "UI" -> Optional.of(ACCESS_UI);
            case "ATTACK" -> Optional.of(ATTACK_COLONISTS);
            default -> Optional.empty();
        };
    }
}
