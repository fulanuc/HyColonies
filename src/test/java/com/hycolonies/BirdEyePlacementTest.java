package com.hycolonies;

import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.hytale.BirdEyeCameraRig;
import com.hycolonies.hytale.BirdEyePlacementController;
import com.hycolonies.hytale.BirdEyePlacementSession;
import com.hycolonies.hytale.BirdEyeSessionRegistry;
import com.hycolonies.hytale.BirdEyeWireframePreview;
import com.hycolonies.hytale.PlacementGroundRules;
import com.hypixel.hytale.protocol.ClientCameraView;
import com.hypixel.hytale.protocol.DebugShape;
import com.hypixel.hytale.protocol.MouseInputTargetType;
import com.hypixel.hytale.protocol.MouseInputType;
import com.hypixel.hytale.protocol.RotationType;
import com.hypixel.hytale.protocol.ServerCameraSettings;
import com.hypixel.hytale.protocol.packets.camera.SetServerCamera;
import com.hypixel.hytale.protocol.packets.player.DisplayDebug;
import com.hypixel.hytale.server.core.modules.debug.DebugUtils;
import org.joml.Matrix4d;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class BirdEyePlacementTest {

    @Tag("fast")
    @Test
    void sessionMovesCardinalDirectionsAndTogglesStepOneAndFive() {
        UUID player = UUID.randomUUID();
        BirdEyePlacementSession session = new BirdEyePlacementSession(
                player, "Vale Verde", ColonySpecialization.FARMING, 100, 64, 200
        );

        assertEquals(1, session.getStepSize());
        assertEquals(0, session.getRotationSteps());
        assertEquals(0, session.getRotationDegrees());
        assertTrue(session.isValid());

        // Step 1 moves
        session.move(BirdEyePlacementSession.Direction.NORTH);
        assertEquals(100, session.getAnchorX());
        assertEquals(199, session.getAnchorZ());

        session.move(BirdEyePlacementSession.Direction.EAST);
        assertEquals(101, session.getAnchorX());
        assertEquals(199, session.getAnchorZ());

        session.move(BirdEyePlacementSession.Direction.SOUTH);
        assertEquals(101, session.getAnchorX());
        assertEquals(200, session.getAnchorZ());

        session.move(BirdEyePlacementSession.Direction.WEST);
        assertEquals(100, session.getAnchorX());
        assertEquals(200, session.getAnchorZ());

        // Toggle step to 5
        assertEquals(5, session.toggleStepSize());
        assertEquals(5, session.getStepSize());

        session.move(BirdEyePlacementSession.Direction.NORTH);
        session.move(BirdEyePlacementSession.Direction.EAST);
        assertEquals(105, session.getAnchorX());
        assertEquals(195, session.getAnchorZ());

        session.move(BirdEyePlacementSession.Direction.SOUTH);
        session.move(BirdEyePlacementSession.Direction.WEST);
        assertEquals(100, session.getAnchorX());
        assertEquals(200, session.getAnchorZ());

        // Toggle step back to 1
        assertEquals(1, session.toggleStepSize());
        assertEquals(1, session.getStepSize());
    }

    @Tag("fast")
    @Test
    void sessionRotatesNinetyDegreesWithWrapAround() {
        BirdEyePlacementSession session = new BirdEyePlacementSession(
                UUID.randomUUID(), "Forte Norte", ColonySpecialization.MINING, 0, 70, 0
        );

        assertEquals(0, session.getRotationDegrees());
        assertEquals(1, session.rotateClockwise());
        assertEquals(90, session.getRotationDegrees());
        assertEquals(2, session.rotateClockwise());
        assertEquals(180, session.getRotationDegrees());
        assertEquals(3, session.rotateClockwise());
        assertEquals(270, session.getRotationDegrees());
        assertEquals(0, session.rotateClockwise());
        assertEquals(0, session.getRotationDegrees());
    }

    @Tag("fast")
    @Test
    void sessionLifecycleTracksPerPlayerStateAndCleanCancellation() {
        BirdEyeSessionRegistry registry = new BirdEyeSessionRegistry();
        UUID playerA = UUID.randomUUID();
        UUID playerB = UUID.randomUUID();

        assertFalse(registry.isPlacing(playerA));
        assertEquals(0, registry.activeCount());

        BirdEyePlacementSession sA = new BirdEyePlacementSession(
                playerA, "Aldeia Sol", ColonySpecialization.TRADE_HUB, 10, 64, 10
        );
        BirdEyePlacementSession sB = new BirdEyePlacementSession(
                playerB, "Porto Sul", ColonySpecialization.MIXED, 50, 68, -20
        );
        registry.begin(sA);
        registry.begin(sB);

        assertTrue(registry.isPlacing(playerA));
        assertTrue(registry.isPlacing(playerB));
        assertEquals(2, registry.activeCount());
        assertSame(sA, registry.get(playerA).orElseThrow());

        // Cancelling player A leaves player B intact
        assertTrue(registry.cancel(playerA).isPresent());
        assertFalse(registry.isPlacing(playerA));
        assertTrue(registry.isPlacing(playerB));
        assertEquals(1, registry.activeCount());

        // CancelAll clears remaining sessions for shutdown
        List<BirdEyePlacementSession> remaining = registry.cancelAll();
        assertEquals(1, remaining.size());
        assertEquals(playerB, remaining.get(0).getPlayerId());
        assertEquals(0, registry.activeCount());
    }

    @Tag("fast")
    @Test
    void groundValidationChecksBoundsReachAndExistingColonySpacing() {
        List<PlacementGroundRules.SitePoint> sites = List.of(
                new PlacementGroundRules.SitePoint("Aldeia Velha", 100, 100)
        );

        PlacementGroundRules.Check outOfWorld = PlacementGroundRules.validate(
                new PlacementGroundRules.GroundPoint(150, 0, 100), 140.0, 100.0, sites
        );
        assertFalse(outOfWorld.ok());
        assertEquals(PlacementGroundRules.Verdict.OUT_OF_WORLD, outOfWorld.verdict());
        assertNotNull(BirdEyePlacementController.describeValidation(outOfWorld));

        PlacementGroundRules.Check tooFar = PlacementGroundRules.validate(
                new PlacementGroundRules.GroundPoint(300, 64, 100), 100.0, 100.0, sites
        );
        assertFalse(tooFar.ok());
        assertEquals(PlacementGroundRules.Verdict.TOO_FAR, tooFar.verdict());
        assertTrue(BirdEyePlacementController.describeValidation(tooFar).contains("72"));

        PlacementGroundRules.Check tooClose = PlacementGroundRules.validate(
                new PlacementGroundRules.GroundPoint(110, 64, 105), 110.0, 105.0, sites
        );
        assertFalse(tooClose.ok());
        assertEquals(PlacementGroundRules.Verdict.TOO_CLOSE, tooClose.verdict());
        assertEquals("Aldeia Velha", tooClose.conflictName());
        assertTrue(BirdEyePlacementController.describeValidation(tooClose).contains("Aldeia Velha"));

        PlacementGroundRules.Check ok = PlacementGroundRules.validate(
                new PlacementGroundRules.GroundPoint(140, 64, 100), 120.5, 100.5, sites
        );
        assertTrue(ok.ok());
        assertNull(BirdEyePlacementController.describeValidation(ok));
    }

    @Tag("fast")
    @Test
    void overheadCameraCentersOnAnchorOffsetAndReleasesCleanly() {
        ServerCameraSettings settings = BirdEyeCameraRig.overheadSettings(
                BirdEyeCameraRig.OVERHEAD_DISTANCE, 12.5, 2.0, -8.5
        );
        assertTrue(settings.displayCursor);
        assertFalse(settings.displayReticle);
        assertFalse(settings.sendMouseMotion);
        assertFalse(settings.isFirstPerson);
        assertEquals(BirdEyeCameraRig.OVERHEAD_DISTANCE, settings.distance);
        assertEquals(RotationType.Custom, settings.rotationType);
        assertNotNull(settings.rotation);
        assertEquals(BirdEyeCameraRig.DOWNWARD_PITCH, settings.rotation.pitch, 1e-6);
        assertNotNull(settings.positionOffset);
        assertEquals(12.5, settings.positionOffset.x, 1e-6);
        assertEquals(2.0, settings.positionOffset.y, 1e-6);
        assertEquals(-8.5, settings.positionOffset.z, 1e-6);
        assertEquals(MouseInputType.LookAtPlane, settings.mouseInputType);
        assertEquals(MouseInputTargetType.Block, settings.mouseInputTargetType);

        assertEquals(BirdEyeCameraRig.MIN_DISTANCE, BirdEyeCameraRig.overheadSettings(1f).distance);
        assertEquals(BirdEyeCameraRig.MAX_DISTANCE, BirdEyeCameraRig.overheadSettings(500f).distance);
        assertEquals(BirdEyeCameraRig.OVERHEAD_DISTANCE, BirdEyeCameraRig.clampDistance(Float.NaN));

        SetServerCamera enter = BirdEyeCameraRig.overheadPacket(BirdEyeCameraRig.OVERHEAD_DISTANCE, 3.0, 0.0, -4.0);
        assertEquals(ClientCameraView.Custom, enter.clientCameraView);
        assertTrue(enter.isLocked);
        assertNotNull(enter.cameraSettings);

        SetServerCamera release = BirdEyeCameraRig.releasePacket();
        assertEquals(ClientCameraView.Custom, release.clientCameraView);
        assertFalse(release.isLocked);
        assertNull(release.cameraSettings);
    }

    @Tag("fast")
    @Test
    void wireframePreviewBuildsGreenWhenValidRedWhenInvalidAndRotatesFrontMarker() {
        List<DisplayDebug> validPackets = BirdEyeWireframePreview.buildPackets(20, 64, 30, 0, true);
        assertFalse(validPackets.isEmpty());
        for (DisplayDebug p : validPackets) {
            assertEquals(DebugUtils.COLOR_LIME, p.color);
            assertEquals(BirdEyeWireframePreview.DISPLAY_FLAGS, p.flags);
            assertNotNull(p.matrix);
            assertEquals(16, p.matrix.length);
        }

        List<DisplayDebug> invalidPackets = BirdEyeWireframePreview.buildPackets(20, 64, 30, 1, false);
        assertEquals(validPackets.size(), invalidPackets.size());
        for (DisplayDebug p : invalidPackets) {
            assertEquals(DebugUtils.COLOR_RED, p.color);
        }

        // Front marker moves to North (-Z), East (+X), South (+Z), West (-X) as rotationSteps changes 0..3
        BirdEyeWireframePreview.EdgeSegment northMarker = BirdEyeWireframePreview.buildFootprintEdges(0, 64, 0, 0).get(12);
        BirdEyeWireframePreview.EdgeSegment eastMarker = BirdEyeWireframePreview.buildFootprintEdges(0, 64, 0, 1).get(12);
        BirdEyeWireframePreview.EdgeSegment southMarker = BirdEyeWireframePreview.buildFootprintEdges(0, 64, 0, 2).get(12);
        BirdEyeWireframePreview.EdgeSegment westMarker = BirdEyeWireframePreview.buildFootprintEdges(0, 64, 0, 3).get(12);

        assertTrue(northMarker.z1() < -BirdEyeWireframePreview.OUTER_HALF_EXTENT);
        assertTrue(eastMarker.x1() > BirdEyeWireframePreview.OUTER_HALF_EXTENT + 1.0);
        assertTrue(southMarker.z1() > BirdEyeWireframePreview.OUTER_HALF_EXTENT + 1.0);
        assertTrue(westMarker.x1() < -BirdEyeWireframePreview.OUTER_HALF_EXTENT);

        // Zero-length segment returns null matrix cleanly
        Matrix4d degenerate = BirdEyeWireframePreview.buildCylinderMatrix(
                new BirdEyeWireframePreview.EdgeSegment(1, 2, 3, 1, 2, 3), 0.08
        );
        assertNull(degenerate);
    }
}
