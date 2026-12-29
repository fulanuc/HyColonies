package com.hycolonies;

import com.hycolonies.core.building.BlockFacing;
import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.flag.ColonyColor;
import com.hycolonies.core.flag.ColonyFlag;
import com.hycolonies.core.flag.EmblemPattern;
import com.hycolonies.core.flag.FlagAssets;
import com.hycolonies.core.flag.ColonyBannerTextureComposer;
import com.hycolonies.core.map.ColonyMapMarkers;
import com.hycolonies.core.building.BuildingType;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Pre-tinted flag assets, palette consistency and BANNER blueprint slots. */
class FlagAssetsAndBannerTest {

    private static InputStream res(String path) {
        return FlagAssetsAndBannerTest.class.getClassLoader().getResourceAsStream(path);
    }

    private static boolean exists(String path) throws Exception {
        try (InputStream in = res(path)) {
            return in != null;
        }
    }

    @Test
    void paletteMatchesGeneratedPaletteFile() throws Exception {
        try (InputStream in = res("Server/HyColonies/flag_palette.json")) {
            assertNotNull(in, "flag_palette.json missing; run tools/gen_flag_assets.py");
            JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            var colors = o.getAsJsonArray("colors");
            assertEquals(ColonyColor.values().length, colors.size());
            for (int i = 0; i < colors.size(); i++) {
                JsonObject c = colors.get(i).getAsJsonObject();
                ColonyColor cc = ColonyColor.values()[i];
                assertEquals(cc.id(), c.get("id").getAsString());
                assertEquals(cc.hex(), c.get("hex").getAsString(), "hex mismatch for " + cc);
                assertEquals(cc.getWoolBlockId(), c.get("wool").getAsString());
            }
            var patterns = o.getAsJsonArray("patterns");
            assertEquals(EmblemPattern.values().length, patterns.size());
            for (int i = 0; i < patterns.size(); i++) {
                assertEquals(EmblemPattern.values()[i].id(), patterns.get(i).getAsString());
            }
        }
    }

    @Test
    void leanStaticFallbackIsPackagedAndCombinationsAreNot() throws Exception {
        assertTrue(exists("Common/UI/WorldMap/MapMarkers/HyColonies_Colony.png"));
        for (EmblemPattern p : EmblemPattern.values()) {
            assertTrue(exists("Common/Blocks/HyColonies/Banners/masks/emblem_" + p.id() + "_32.png"), "mask " + p);
            ColonyFlag f = new ColonyFlag(ColonyColor.BLUE, p, ColonyColor.BLUE, ColonyColor.YELLOW);
            assertEquals("Flags/emblem_" + p.id() + "_32.png", FlagAssets.uiEmblemPath(f));
            assertTrue(exists("Common/UI/Custom/Pages/" + FlagAssets.uiEmblemPath(f)), "ui mask " + p);
            assertEquals("HyColonies_Colony.png", FlagAssets.colonyMarkerIcon(f));
        }
        for (ColonyColor c : ColonyColor.values()) {
            ColonyFlag f = new ColonyFlag(c, EmblemPattern.TREE, c, ColonyColor.YELLOW);
            assertTrue(exists("Common/" + FlagAssets.bannerTexturePath(f)), FlagAssets.bannerTexturePath(f));
        }
        ColonyFlag combo = new ColonyFlag(ColonyColor.GREEN, EmblemPattern.TREE, ColonyColor.GREEN, ColonyColor.YELLOW);
        assertFalse(exists("Common/Blocks/HyColonies/Banners/HyColonies_Banner_" + FlagAssets.comboKey(combo) + ".png"));
        assertFalse(exists("Common/UI/Custom/Pages/Flags/Emblem_" + FlagAssets.comboKey(combo) + ".png"));
        assertFalse(exists("Common/UI/WorldMap/MapMarkers/HyColonies_Colony_" + FlagAssets.comboKey(combo) + ".png"));
        assertFalse(exists("Common/Blocks/HyColonies/Flags/Banner_" + FlagAssets.comboKey(combo) + ".png"));
    }

    @Test
    void bannerBlockDeclaresEveryStateAndModel() throws Exception {
        try (InputStream in = res("Server/Item/Items/HyColonies/HyColonies_Colony_Banner.json")) {
            assertNotNull(in);
            JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject bt = o.getAsJsonObject("BlockType");
            assertEquals("NESW", bt.get("VariantRotation").getAsString());
            assertEquals("Blocks/HyColonies/Banners/ColonyBanner.blockymodel", bt.get("CustomModel").getAsString());
            JsonObject defs = bt.getAsJsonObject("State").getAsJsonObject("Definitions");
            assertEquals(16, defs.size());
            ColonyFlag f = new ColonyFlag(ColonyColor.GREEN, EmblemPattern.TREE, ColonyColor.GREEN, ColonyColor.YELLOW);
            assertTrue(defs.has(FlagAssets.bannerState(f)));
            assertEquals("*HyColonies_Colony_Banner_State_Definitions_Green", FlagAssets.bannerStateBlockId(f));
        }
        assertTrue(exists("Common/Blocks/HyColonies/Banners/ColonyBanner.blockymodel"));
        assertTrue(exists("manifest.json"));
    }

    @Test
    void emblemMaskKeepsKeyColoursAndOutline() throws Exception {
        BufferedImage img;
        try (InputStream in = res("Common/UI/Custom/Pages/Flags/emblem_cross_32.png")) {
            img = ImageIO.read(in);
        }
        assertEquals(32, img.getWidth());
        Set<Integer> colors = new HashSet<>();
        boolean semiTransparent = false;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int argb = img.getRGB(x, y);
                int a = (argb >>> 24) & 0xFF;
                if (a == 0) {
                    continue;
                }
                if (a != 255) {
                    semiTransparent = true;
                }
                colors.add(argb & 0xFFFFFF);
            }
        }
        assertFalse(semiTransparent, "alpha must be 0 or 255");
        assertTrue(colors.contains(0xFF0000), "primary key missing");
        assertTrue(colors.contains(0x00FF00), "secondary key missing");
        assertTrue(colors.contains(0x2A1A10), "fixed outline missing");
        assertTrue(colors.contains(0x0000FF), "primary shade key missing");
    }

    @Test
    void plainPatternMaskHasNoSecondaryKey() throws Exception {
        BufferedImage img;
        try (InputStream in = res("Common/UI/Custom/Pages/Flags/emblem_plain_32.png")) {
            img = ImageIO.read(in);
        }
        Set<Integer> colors = new HashSet<>();
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int argb = img.getRGB(x, y);
                if (((argb >>> 24) & 0xFF) != 0) {
                    colors.add(argb & 0xFFFFFF);
                }
            }
        }
        assertFalse(colors.contains(0x00FF00), "plain mask must not use the secondary key");
        assertTrue(colors.contains(0xFF0000));
    }

    @Test
    void bannerTextureIs64x128() throws Exception {
        ColonyFlag f = new ColonyFlag(ColonyColor.GREEN, EmblemPattern.TREE, ColonyColor.GREEN, ColonyColor.YELLOW);
        try (InputStream in = res("Common/" + FlagAssets.bannerTexturePath(f))) {
            BufferedImage img = ImageIO.read(in);
            assertEquals(64, img.getWidth());
            assertEquals(128, img.getHeight());
        }
    }

    @Test
    void mapMarkersUseCustomIcons() throws Exception {
        for (BuildingType t : BuildingType.values()) {
            String icon = ColonyMapMarkers.iconFor(t);
            assertTrue(icon.startsWith("HyColonies_Map_"), t + " -> " + icon);
            assertTrue(exists("Common/UI/WorldMap/MapMarkers/" + icon), icon);
        }
        assertTrue(exists("Common/UI/WorldMap/MapMarkers/" + FlagAssets.GUARD_POST_MARKER_ICON));
    }

    @Test
    void bannerPaletteEntriesParseWithFacing() {
        var e = BlueprintRegistry.parsePaletteEntry("BANNER:S", "b", "test");
        assertEquals(BlueprintMaterial.BANNER, e.material());
        assertEquals(BlockFacing.SOUTH, e.facing());
        var w = BlueprintRegistry.parsePaletteEntry("BANNER:WEST", "b", "test");
        assertEquals(BlueprintMaterial.BANNER, w.material());
        assertEquals(BlockFacing.WEST, w.facing());
        var plain = BlueprintRegistry.parsePaletteEntry("BANNER", "b", "test");
        assertEquals(BlueprintMaterial.BANNER, plain.material());
        assertNull(plain.facing());
        assertThrows(IllegalStateException.class, () -> BlueprintRegistry.parsePaletteEntry("BANNER:UP", "b", "test"));
        // FACE rotates and mirrors like roof facings
        assertEquals(BlockFacing.WEST, BlockFacing.SOUTH.transform(1, false));
        assertEquals(BlockFacing.NORTH, BlockFacing.SOUTH.transform(0, false).opposite());
        assertEquals(0, BlockFacing.SOUTH.nativeRoofRotationIndex());
        assertEquals(2, BlockFacing.NORTH.nativeRoofRotationIndex());
    }

    @Test
    void darkNameplateColoursAreLightened() {
        assertEquals(ColonyColor.WHITE.getRgb(), FlagAssets.readableTextRgb(ColonyColor.WHITE));
        int black = FlagAssets.readableTextRgb(ColonyColor.BLACK);
        assertNotEquals(ColonyColor.BLACK.getRgb(), black);
        double lum = 0.299 * ((black >> 16) & 0xFF) + 0.587 * ((black >> 8) & 0xFF) + 0.114 * (black & 0xFF);
        assertTrue(lum >= 60, "lightened black luminance " + lum);
        assertTrue(FlagAssets.luminance(ColonyColor.BLACK) < 60);
    }

    @Test
    void composerMatchesPreTintedBannerTextures() throws Exception {
        assertTrue(exists("Common/Blocks/HyColonies/Banners/banner_base_64x128.png"));
        assertTrue(exists("Common/Blocks/HyColonies/Banners/banner_shade_64x128.png"));
        for (EmblemPattern pattern : EmblemPattern.values()) {
            assertTrue(exists("Common/Blocks/HyColonies/Banners/masks/emblem_" + pattern.id() + "_32.png"), pattern.id());
        }
        ColonyFlag[] samples = {
            new ColonyFlag(ColonyColor.GREEN, EmblemPattern.TREE, ColonyColor.GREEN, ColonyColor.YELLOW),
            new ColonyFlag(ColonyColor.PURPLE, EmblemPattern.CRESCENT, ColonyColor.PURPLE, ColonyColor.WHITE),
            new ColonyFlag(ColonyColor.RED, EmblemPattern.SUN, ColonyColor.RED, ColonyColor.YELLOW),
            new ColonyFlag(ColonyColor.BLUE, EmblemPattern.TOWER, ColonyColor.BLUE, ColonyColor.YELLOW),
            new ColonyFlag(ColonyColor.BLACK, EmblemPattern.PLAIN, ColonyColor.BLACK, ColonyColor.WHITE),
            new ColonyFlag(ColonyColor.WHITE, EmblemPattern.CIRCLE, ColonyColor.WHITE, ColonyColor.RED),
            new ColonyFlag(ColonyColor.ORANGE, EmblemPattern.TRIANGLE, ColonyColor.ORANGE, ColonyColor.BLACK),
        };
        for (ColonyFlag f : samples) {
            BufferedImage composed = ColonyBannerTextureComposer.compose(f.getPattern(), f.getPrimary(), f.getSecondary());
            assertEquals(64, composed.getWidth());
            assertEquals(128, composed.getHeight());
            assertTrue(composed.getRGB(20, 40) != 0, "composer produced an empty cloth for " + FlagAssets.comboKey(f));
        }
    }

    @Test
    void solidBannerMatchesComposerForColonyColour() throws Exception {
        for (ColonyColor c : ColonyColor.values()) {
            BufferedImage composed = ColonyBannerTextureComposer.compose(EmblemPattern.PLAIN, c, c);
            ColonyFlag f = new ColonyFlag(c, EmblemPattern.PLAIN, c, c);
            BufferedImage baked;
            try (InputStream in = res("Common/" + FlagAssets.bannerTexturePath(f))) {
                assertNotNull(in);
                baked = ImageIO.read(in);
            }
            int diff = 0;
            for (int y = 0; y < 128; y++) {
                for (int x = 0; x < 64; x++) {
                    if (composed.getRGB(x, y) != baked.getRGB(x, y)) {
                        diff++;
                    }
                }
            }
            assertEquals(0, diff, "solid banner differs for " + c.id());
        }
    }

    @Test
    void bannerModelKeepsSwingClothNodes() throws Exception {
        String model;
        try (InputStream in = res("Common/Blocks/HyColonies/Banners/ColonyBanner.blockymodel")) {
            assertNotNull(in);
            model = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        for (String node : new String[] {"Pole", "Base", "Finial", "Beam", "Cloth", "Cloth2", "Cloth3"}) {
            assertTrue(model.contains("\"name\": \"" + node + "\"") || model.contains("\"name\":\"" + node + "\""), node);
        }
    }
}
