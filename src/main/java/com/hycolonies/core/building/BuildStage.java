package com.hycolonies.core.building;

/**
 * Ordered construction phases executed by a Builder colonist on a {@link BuildOrder}.
 */
public enum BuildStage {
    CLEAR(0, "Limpando terreno"),
    FRAME(1, "Estrutura"),
    SOLID(2, "Paredes"),
    DECORATE(3, "Acabamento"),
    COMPLETE(4, "Concluido");

    private final int order;
    private final String label;

    BuildStage(int order, String label) {
        this.order = order;
        this.label = label;
    }

    public int getOrder() {
        return order;
    }

    public String getLabel() {
        return label;
    }

    public BuildStage next() {
        return switch (this) {
            case CLEAR -> FRAME;
            case FRAME -> SOLID;
            case SOLID -> DECORATE;
            case DECORATE, COMPLETE -> COMPLETE;
        };
    }
}
