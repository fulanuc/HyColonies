package com.hycolonies.hytale;

import com.hycolonies.core.ColonySpecialization;

import java.util.UUID;

/**
 * Active grid-anchor bird's-eye colony placement session for a single player.
 */
public final class BirdEyePlacementSession {

    public static final int STEP_FINE = 1;
    public static final int STEP_COARSE = 5;

    public enum Direction {
        NORTH(0, -1),
        SOUTH(0, 1),
        EAST(1, 0),
        WEST(-1, 0);

        private final int dx;
        private final int dz;

        Direction(int dx, int dz) {
            this.dx = dx;
            this.dz = dz;
        }

        public int dx() {
            return dx;
        }

        public int dz() {
            return dz;
        }
    }

    private final UUID playerId;
    private final String colonyName;
    private final ColonySpecialization specialization;
    private final CityCaneTier caneTier;
    private final int maxRadius;
    private final int maxCameraHeight;

    private int anchorX;
    private int anchorY;
    private int anchorZ;
    private int stepSize;
    private int rotationSteps;
    private float currentCameraHeight;
    private String validationMessage;
    private String buildingColonyId;
    private String buildingType;
    private String buildingVariant;
    private boolean buildingMirrored;
    private int cameraLift;
    private boolean choosingBuilding;
    private int diagramTypeIdx = 1;
    private int diagramVariantIdx;

    public BirdEyePlacementSession(
            UUID playerId,
            String colonyName,
            ColonySpecialization specialization,
            int anchorX,
            int anchorY,
            int anchorZ
    ) {
        this(
                playerId,
                colonyName,
                specialization,
                anchorX,
                anchorY,
                anchorZ,
                null,
                (int) PlacementGroundRules.MAX_PLACEMENT_DISTANCE,
                (int) BirdEyeCameraRig.OVERHEAD_DISTANCE
        );
    }

    public BirdEyePlacementSession(
            UUID playerId,
            String colonyName,
            ColonySpecialization specialization,
            int anchorX,
            int anchorY,
            int anchorZ,
            CityCaneTier caneTier,
            int maxRadius,
            int maxCameraHeight
    ) {
        if (playerId == null) {
            throw new IllegalArgumentException("playerId cannot be null");
        }
        if (colonyName == null || colonyName.isBlank()) {
            throw new IllegalArgumentException("colonyName cannot be blank");
        }
        this.playerId = playerId;
        this.colonyName = colonyName.trim();
        this.specialization = specialization != null ? specialization : ColonySpecialization.MIXED;
        this.caneTier = caneTier;
        this.maxRadius = maxRadius > 0 ? maxRadius : (int) PlacementGroundRules.MAX_PLACEMENT_DISTANCE;
        this.maxCameraHeight = maxCameraHeight > 0 ? maxCameraHeight : (int) BirdEyeCameraRig.OVERHEAD_DISTANCE;
        this.anchorX = anchorX;
        this.anchorY = anchorY;
        this.anchorZ = anchorZ;
        this.stepSize = STEP_FINE;
        this.rotationSteps = 0;
        this.currentCameraHeight = this.maxCameraHeight;
        this.validationMessage = null;
    }

    public void setBuildingPlacement(String colonyId, String type, String variant, boolean mirrored) {
        this.buildingColonyId = colonyId;
        this.buildingType = type;
        this.buildingVariant = variant;
        this.buildingMirrored = mirrored;
    }

    public int getCameraLift() { return cameraLift; }
    public void addCameraLift(int delta) {
        cameraLift = Math.max(-8, Math.min(24, cameraLift + delta));
    }
    public boolean isChoosingBuilding() { return choosingBuilding || buildingType != null; }
    public void setChoosingBuilding(boolean v) { choosingBuilding = v; }
    public int getDiagramTypeIdx() { return diagramTypeIdx; }
    public void setDiagramTypeIdx(int v) { diagramTypeIdx = v; }
    public int getDiagramVariantIdx() { return diagramVariantIdx; }
    public void setDiagramVariantIdx(int v) { diagramVariantIdx = v; }

    public boolean isBuildingPlacement() {
        return buildingType != null;
    }

    public String getBuildingColonyId() { return buildingColonyId; }
    public String getBuildingType() { return buildingType; }
    public String getBuildingVariant() { return buildingVariant; }
    public boolean isBuildingMirrored() { return buildingMirrored; }

    public UUID getPlayerId() {
        return playerId;
    }

    public String getColonyName() {
        return colonyName;
    }

    public ColonySpecialization getSpecialization() {
        return specialization;
    }

    public CityCaneTier getCaneTier() {
        return caneTier;
    }

    public int getMaxRadius() {
        return maxRadius;
    }

    public int getMaxCameraHeight() {
        return maxCameraHeight;
    }

    public float getCurrentCameraHeight() {
        return currentCameraHeight;
    }

    public void setCurrentCameraHeight(float currentCameraHeight) {
        this.currentCameraHeight = currentCameraHeight;
    }

    public int getAnchorX() {
        return anchorX;
    }

    public int getAnchorY() {
        return anchorY;
    }

    public int getAnchorZ() {
        return anchorZ;
    }

    public int getStepSize() {
        return stepSize;
    }

    public int getRotationSteps() {
        return rotationSteps;
    }

    public int getRotationDegrees() {
        return rotationSteps * 90;
    }

    public String getValidationMessage() {
        return validationMessage;
    }

    public boolean isValid() {
        return validationMessage == null;
    }

    public PlacementGroundRules.GroundPoint toGroundPoint() {
        return new PlacementGroundRules.GroundPoint(anchorX, anchorY, anchorZ);
    }

    public void move(Direction direction) {
        if (direction == null) {
            return;
        }
        this.anchorX += direction.dx() * stepSize;
        this.anchorZ += direction.dz() * stepSize;
    }

    public void setAnchorY(int anchorY) {
        this.anchorY = anchorY;
    }

    public int toggleStepSize() {
        this.stepSize = (this.stepSize == STEP_FINE) ? STEP_COARSE : STEP_FINE;
        return this.stepSize;
    }

    public int rotateClockwise() {
        this.rotationSteps = (this.rotationSteps + 1) & 3;
        return this.rotationSteps;
    }

    public void setValidationMessage(String validationMessage) {
        this.validationMessage = (validationMessage == null || validationMessage.isBlank())
                ? null
                : validationMessage;
    }
}
