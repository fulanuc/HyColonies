package com.hycolonies.core.colonist;

import java.util.Objects;

/**
 * Visual request/interaction bubble shown above a colonist's head (via Hytale Nameplate)
 * and listed in the Clipboard / {@code /hycolonies requests} UI.
 */
public class ColonistBubble {

    public enum Kind {
        NONE,
        MISSING_MATERIAL,
        MISSING_TOOL,
        HUNGRY,
        WAITING_DELIVERY,
        CARRYING_DELIVERY
    }

    private Kind kind = Kind.NONE;
    private String text = "";
    private String requestId;

    public ColonistBubble() {
    }

    public ColonistBubble(Kind kind, String text, String requestId) {
        this.kind = kind != null ? kind : Kind.NONE;
        this.text = text != null ? text : "";
        this.requestId = requestId;
    }

    public static ColonistBubble none() {
        return new ColonistBubble(Kind.NONE, "", null);
    }

    public Kind getKind() {
        return kind != null ? kind : Kind.NONE;
    }

    public void setKind(Kind kind) {
        this.kind = kind != null ? kind : Kind.NONE;
    }

    public String getText() {
        return text != null ? text : "";
    }

    public void setText(String text) {
        this.text = text != null ? text : "";
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public boolean isActive() {
        return getKind() != Kind.NONE && !getText().isBlank();
    }

    public String formatIndicator() {
        if (!isActive()) {
            return "";
        }
        return switch (getKind()) {
            case MISSING_MATERIAL, MISSING_TOOL, HUNGRY -> "[! " + getText() + "]";
            case WAITING_DELIVERY -> "[... " + getText() + "]";
            case CARRYING_DELIVERY -> "[-> " + getText() + "]";
            case NONE -> "";
        };
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ColonistBubble that)) return false;
        return getKind() == that.getKind()
                && Objects.equals(getText(), that.getText())
                && Objects.equals(requestId, that.requestId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(getKind(), getText(), requestId);
    }
}
