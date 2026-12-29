package com.hycolonies;

import com.hycolonies.core.flag.FlagAssets;
import com.hycolonies.core.flag.ColonyFlag;
import com.hycolonies.core.flag.ColonyColor;
import com.hycolonies.core.flag.EmblemPattern;
import com.hycolonies.core.ui.ColonyUiData;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Guards the two Custom UI bugs found with 0.1.2:
 * <ul>
 *   <li>flag editor disconnected the client ("Failed to parse or resolve document for Custom UI
 *       AppendInline command. Selector: #PatternGrid") because the inline put a top-level
 *       {@code Background} on a Button and an unquoted texture path;</li>
 *   <li>building list / event log icons showed the red X because runtime {@code set} paths were
 *       written relative to Pages/ instead of the Custom UI root.</li>
 * </ul>
 */
class UiInlineAndTexturePathTest {

    private static final Path UI_JAVA = Path.of("src/main/java/com/hycolonies/hytale/ui");
    private static final Path UI_ROOT = Path.of("src/main/resources/Common/UI/Custom");

    private static List<Path> javaFiles() throws IOException {
        try (Stream<Path> w = Files.walk(Path.of("src/main/java"))) {
            return w.filter(p -> p.toString().endsWith(".java")).toList();
        }
    }

    @Test
    void inlineDocumentsHaveNoTopLevelButtonBackgroundAndQuoteTexturePaths() throws IOException {
        List<String> bad = new ArrayList<>();
        Pattern topLevelButtonBg = Pattern.compile("Button[^\"{}]*\\{[^}\"]*?;\\s*Background\\s*:");
        Pattern unquotedTexture = Pattern.compile("Background:\\s*[A-Za-z_.][A-Za-z0-9_./-]*\\.png");
        for (Path p : javaFiles()) {
            String src = Files.readString(p);
            if (!src.contains("appendInline")) {
                continue;
            }
            Matcher m = topLevelButtonBg.matcher(src);
            while (m.find()) {
                bad.add(p.getFileName() + ": top-level Background on Button in inline: " + m.group());
            }
            m = unquotedTexture.matcher(src);
            while (m.find()) {
                bad.add(p.getFileName() + ": unquoted texture path: " + m.group());
            }
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    @Test
    void flagEditorUsesAppendedPatternCellsInsteadOfInlineButtons() throws IOException {
        String src = Files.readString(UI_JAVA.resolve("FlagEditorPage.java"));
        assertFalse(src.contains("Button #Pat\""), "pattern buttons must come from the cell template");
        assertTrue(src.contains("PATTERN_CELL_PATH"));
        assertTrue(Files.exists(UI_ROOT.resolve("Pages/HyColoniesFlagPatternCell.ui")));
        String cell = Files.readString(UI_ROOT.resolve("Pages/HyColoniesFlagPatternCell.ui"));
        assertTrue(cell.contains("\"Flags/emblem_plain_32.png\""));
    }

    @Test
    void runtimeTexturePathsResolveFromCustomUiRoot() {
        for (String icon : List.of("Icons/Building_House.png", "Icons/Event_Alert.png")) {
            String path = ColonyUiData.fromUiRoot(icon);
            assertEquals("HyColonies/" + icon, path);
            assertTrue(Files.exists(UI_ROOT.resolve(path)), path);
        }
        for (EmblemPattern p : EmblemPattern.values()) {
            String mask = ColonyUiData.emblemMaskFromPages(p);
            assertTrue(mask.startsWith("Pages/Flags/"), mask);
            assertTrue(Files.exists(UI_ROOT.resolve(mask)), mask);
        }
        assertEquals("Flags/emblem_cross_32.png",
                FlagAssets.uiEmblemPath(new ColonyFlag(ColonyColor.WHITE, EmblemPattern.CROSS, ColonyColor.WHITE, ColonyColor.WHITE)));
    }

    @Test
    void noRuntimeBackgroundSetUsesPagesRelativePaths() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Path p : javaFiles()) {
            List<String> lines = Files.readAllLines(p);
            for (int i = 0; i < lines.size(); i++) {
                String l = lines.get(i);
                if (l.contains(".Background\"") && (l.contains("fromPages(") || l.contains("\"../"))) {
                    bad.add(p.getFileName() + ":" + (i + 1) + " " + l.trim());
                }
                if (l.contains(".Background\", com.hycolonies.core.ui.ColonyUiData.fromPages(")
                        || (l.contains(".Background\"") && i + 1 < lines.size() && lines.get(i + 1).contains("fromPages("))) {
                    bad.add(p.getFileName() + ":" + (i + 1) + " fromPages used in runtime Background set");
                }
            }
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }
}
