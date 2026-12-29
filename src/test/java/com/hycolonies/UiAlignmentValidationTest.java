package com.hycolonies;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Hytale 0.8.3 LabelAlignment only accepts Start, Center and End. A value such as Right or Left makes
 * the client fail with "Failed to load CustomUI documents" (seen in 0.1.1 with
 * HyColoniesMaterialRow.ui and HyColoniesWarehouseStockRow.ui).
 */
class UiAlignmentValidationTest {

    private static final Set<String> LABEL_ALIGNMENT = Set.of("Start", "Center", "End");
    private static final Pattern ALIGNMENT = Pattern.compile("\\b(HorizontalAlignment|VerticalAlignment)\\s*:\\s*([A-Za-z_][A-Za-z0-9_]*)");

    @Test
    void everyUiAlignmentIsStartCenterOrEnd() throws IOException {
        Path root = Path.of("src/main/resources");
        assertTrue(Files.isDirectory(root), "resources dir must exist");
        List<String> bad = new ArrayList<>();
        int files = 0;
        int checked = 0;
        try (Stream<Path> walk = Files.walk(root)) {
            for (Path p : (Iterable<Path>) walk.filter(f -> f.toString().endsWith(".ui"))::iterator) {
                files++;
                List<String> lines = Files.readAllLines(p);
                for (int i = 0; i < lines.size(); i++) {
                    Matcher m = ALIGNMENT.matcher(lines.get(i));
                    while (m.find()) {
                        checked++;
                        if (!LABEL_ALIGNMENT.contains(m.group(2))) {
                            bad.add(root.relativize(p) + ":" + (i + 1) + " " + m.group(1) + ": " + m.group(2));
                        }
                    }
                }
            }
        }
        assertTrue(files > 0, "no .ui files found");
        assertTrue(checked > 0, "no alignment properties found");
        assertTrue(bad.isEmpty(), "Invalid LabelAlignment (use Start, Center or End): " + bad);
    }

    @Test
    void rightAndLeftAreRejected() {
        for (String v : List.of("Right", "Left", "Top", "Bottom")) {
            Matcher m = ALIGNMENT.matcher("Style: (HorizontalAlignment: " + v + ");");
            assertTrue(m.find());
            assertFalse(LABEL_ALIGNMENT.contains(m.group(2)));
        }
        for (String v : LABEL_ALIGNMENT) {
            Matcher m = ALIGNMENT.matcher("VerticalAlignment: " + v);
            assertTrue(m.find());
            assertTrue(LABEL_ALIGNMENT.contains(m.group(2)));
        }
    }
}
