package com.hycolonies.core.farming;

/**
 * Persisted state of one real farm plot (a FARMLAND cell of a Farm blueprint).
 * World position is the soil block; the crop grows one block above it.
 */
public class FarmPlotState {
    public enum Stage { EMPTY, GROWING, MATURE }

    private String buildingId;
    private int x;
    private int y;
    private int z;
    private Stage stage = Stage.EMPTY;
    /** Growth accumulated in "farmer seconds" (scaled by farm level and skill). */
    private double growthSeconds;
    private long harvests;

    public FarmPlotState() {
    }

    public FarmPlotState(String buildingId, int x, int y, int z) {
        this.buildingId = buildingId;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public void ensureInitialized() {
        if (stage == null) {
            stage = Stage.EMPTY;
        }
    }

    public String getBuildingId() { return buildingId; }
    public int getX() { return x; }
    public int getY() { return y; }
    public int getZ() { return z; }
    public Stage getStage() { return stage; }
    public void setStage(Stage stage) { this.stage = stage == null ? Stage.EMPTY : stage; }
    public double getGrowthSeconds() { return growthSeconds; }
    public void setGrowthSeconds(double growthSeconds) { this.growthSeconds = Math.max(0.0, growthSeconds); }
    public long getHarvests() { return harvests; }
    public void incrementHarvests() { harvests++; }

    public String key() {
        return x + "," + y + "," + z;
    }
}
