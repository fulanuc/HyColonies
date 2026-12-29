package com.hycolonies;

import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.colonist.ColonistSkin;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ColonistSkinIdsTest {

    private static final Set<String> BARE_EARS = Set.of("Default");
    private static final Set<String> FACES = Set.of(
            "Face_Neutral", "Face_Neutral_Freckles", "Face_Sunken", "Face_Tired_Eyes",
            "Face_Stubble", "Face_Scar", "Face_Aged", "Face_Almond_Eyes");
    private static final Set<String> MOUTHS = Set.of("Mouth_Default", "Mouth_Thin", "Mouth_Soft_Smile", "Mouth_Smirk");

    @Test
    @Tag("fast")
    void generatedSkinUsesBareEarFaceAndMouthIds() {
        for (int i = 0; i < 20; i++) {
            for (WorkerRole role : WorkerRole.values()) {
                Map<String, String> skin = ColonistSkin.choose("skin-c" + i, role);
                assertTrue(BARE_EARS.contains(skin.get("ears")), skin.get("ears"));
                assertFalse(skin.get("ears").contains("."));
                assertTrue(FACES.contains(skin.get("face")), skin.get("face"));
                assertTrue(MOUTHS.contains(skin.get("mouth")), skin.get("mouth"));
                assertTrue(skin.get("bodyCharacteristic").startsWith("Default.")
                        || skin.get("bodyCharacteristic").startsWith("Muscular."));
                assertTrue(skin.containsKey("overtop") || skin.containsKey("undertop"), role.name());
            }
        }
        assertEquals("Default", ColonistSkin.choose("skin-c0", WorkerRole.BUILDER).get("ears"));
        assertTrue(ColonistSkin.choose("skin-c0", WorkerRole.BUILDER).get("headAccessory").startsWith("Hard_Hat."));
    }
}
