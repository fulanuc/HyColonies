package com.hycolonies.core.eventlog;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** One persisted entry of a colony's event log. */
public class ColonyEventEntry {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    private long gameDay;
    private long epochMillis;
    private String category;
    private String message;
    private String actorUuid;
    private String actorName;

    public ColonyEventEntry() {
    }

    public ColonyEventEntry(long gameDay, long epochMillis, ColonyEventCategory category, String message,
                            String actorUuid, String actorName) {
        this.gameDay = gameDay;
        this.epochMillis = epochMillis;
        this.category = (category != null ? category : ColonyEventCategory.SYSTEM).name();
        this.message = message;
        this.actorUuid = actorUuid;
        this.actorName = actorName;
    }

    public long getGameDay() { return gameDay; }
    public long getEpochMillis() { return epochMillis; }
    public String getMessage() { return message != null ? message : ""; }
    public String getActorUuid() { return actorUuid; }
    public String getActorName() { return actorName; }

    public ColonyEventCategory getCategory() {
        if (category == null) {
            return ColonyEventCategory.SYSTEM;
        }
        try {
            return ColonyEventCategory.valueOf(category);
        } catch (IllegalArgumentException e) {
            return ColonyEventCategory.SYSTEM;
        }
    }

    public String formatLine() {
        StringBuilder sb = new StringBuilder();
        sb.append("Dia ").append(gameDay);
        if (epochMillis > 0) {
            sb.append(" (").append(TIME.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))).append(")");
        }
        sb.append(" [").append(getCategory().getDisplayName()).append("] ").append(getMessage());
        if (actorName != null && !actorName.isBlank()) {
            sb.append(" - por ").append(actorName);
        }
        return sb.toString();
    }
}
