package com.hycolonies.core.building;

import com.hycolonies.core.WorkerRole;

import java.util.Locale;
import java.util.Optional;

/**
 * Functional building types supported by the blueprint & upgrade system.
 */
public enum BuildingType {
    TOWN_HALL("Prefeitura", null, false, true),
    HOUSE("Casa", null, true, false),
    BUILDER_HUT("Cabana do Construtor", WorkerRole.BUILDER, false, false),
    FARM("Fazenda", WorkerRole.FARMER, false, false),
    LUMBER_CAMP("Madeireira", WorkerRole.LOGGER, false, false),
    WAREHOUSE("Armazém", null, false, false),
    COURIER_HUT("Cabana do Entregador", WorkerRole.COURIER, false, false),
    TAVERN("Taverna", null, true, false);

    public static final int MIN_LEVEL = 1;
    public static final int MAX_LEVEL = 4;

    private final String displayName;
    private final WorkerRole workerRole;
    private final boolean residential;
    private final boolean uniquePerColony;

    BuildingType(String displayName, WorkerRole workerRole, boolean residential, boolean uniquePerColony) {
        this.displayName = displayName;
        this.workerRole = workerRole;
        this.residential = residential;
        this.uniquePerColony = uniquePerColony;
    }

    public String getDisplayName() {
        return displayName;
    }

    public WorkerRole getWorkerRole() {
        return workerRole;
    }

    public boolean isWorkBuilding() {
        return workerRole != null;
    }

    public boolean isResidential() {
        return residential;
    }

    /**
     * Taverns house colonists and host recruitable visitors.
     */
    public boolean isTavern() {
        return "TAVERN".equals(name());
    }

    public boolean isUniquePerColony() {
        return uniquePerColony;
    }

    public boolean isStorageBuilding() {
        return this == WAREHOUSE;
    }

    public static Optional<BuildingType> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String norm = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        for (BuildingType type : values()) {
            if (type.name().equals(norm)) {
                return Optional.of(type);
            }
        }
        return switch (norm) {
            case "TOWNHALL", "PREFEITURA", "HALL" -> Optional.of(TOWN_HALL);
            case "COTTAGE", "CASA", "RESIDENCE" -> Optional.of(HOUSE);
            case "BUILDER", "CONSTRUTOR", "BUILDERS_HUT" -> Optional.of(BUILDER_HUT);
            case "FAZENDA" -> Optional.of(FARM);
            case "LUMBER", "MADEIREIRA", "SAWMILL" -> Optional.of(LUMBER_CAMP);
            case "WAREHOUSE", "ARMAZEM", "DEPOSITO", "STORAGE" -> Optional.of(WAREHOUSE);
            case "COURIER", "COURIERS_HUT", "ENTREGADOR", "DELIVERYMAN", "DELIVERY_HUT" -> Optional.of(COURIER_HUT);
            case "TAVERNA", "ESTALAGEM", "INN" -> Optional.of(TAVERN);
            default -> Optional.empty();
        };
    }
}
