package com.hycolonies;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyStage;
import com.hycolonies.core.SiteOriginType;
import com.hycolonies.core.building.CaneColonyChoice;
import com.hycolonies.hytale.BirdEyePlacementSession;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AerialSessionTest {

    @Tag("fast")
    @Test
    void cameraLiftStaysInRangeAndResetsWithNewSession() {
        BirdEyePlacementSession s = new BirdEyePlacementSession(UUID.randomUUID(), "Colonia", ColonySpecialization.MIXED, 0, 64, 0);
        assertEquals(0, s.getCameraLift());
        s.addCameraLift(4);
        assertEquals(4, s.getCameraLift());
        s.addCameraLift(100);
        assertEquals(24, s.getCameraLift());
        s.addCameraLift(-100);
        assertEquals(-8, s.getCameraLift());
        BirdEyePlacementSession fresh = new BirdEyePlacementSession(UUID.randomUUID(), "Colonia", ColonySpecialization.MIXED, 0, 64, 0);
        assertEquals(0, fresh.getCameraLift());
    }

    @Tag("fast")
    @Test
    void caneUsesBoundColonyOtherwiseNearest() {
        ColonySite a = new ColonySite("solaria", "Solaria", SiteOriginType.PLAYER_COLONY, ColonyStage.PIONEERS_ARRIVED, ColonySpecialization.FARMING, 0, 64, 0, 0L);
        ColonySite b = new ColonySite("planicie2", "Planicie2", SiteOriginType.PLAYER_COLONY, ColonyStage.PIONEERS_ARRIVED, ColonySpecialization.FARMING, 200, 64, 200, 0L);
        assertEquals("solaria", CaneColonyChoice.choose(a, List.of(a, b), 190, 190).getId());
        assertEquals("planicie2", CaneColonyChoice.choose(null, List.of(a, b), 190, 190).getId());
    }
}
