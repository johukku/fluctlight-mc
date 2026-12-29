package com.fluctlight.mc.core.social;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** The core knows no game: it must compile and run without Minecraft, NeoForge and the rest of the mod. */
class CorePurityTest {
    private static final Path CORE = Path.of("src/main/java/com/fluctlight/mc/core");
    private static final Pattern FOREIGN =
            Pattern.compile("\\b(?:net\\.minecraft|net\\.neoforged|com\\.mojang|com\\.fluctlight\\.mc\\.(?!core\\b))[\\w.]*");

    @Test
    void theCoreMentionsNothingOutsideItself() throws IOException {
        List<Path> files;
        try (Stream<Path> walk = Files.walk(CORE)) {
            files = walk.filter(p -> p.toString().endsWith(".java")).toList();
        }
        assertTrue(files.size() > 40, "wrong directory? " + CORE.toAbsolutePath());
        StringBuilder found = new StringBuilder();
        for (Path file : files) {
            Matcher m = FOREIGN.matcher(Files.readString(file));
            while (m.find()) {
                found.append(file.getFileName()).append(": ").append(m.group()).append('\n');
            }
        }
        assertEquals("", found.toString());
    }

    @Test
    void theCheckItselfRecognizesWhatIsForeign() {
        assertTrue(FOREIGN.matcher("import net.minecraft.world.entity.Mob;").find());
        assertTrue(FOREIGN.matcher("net.neoforged.fml.ModList.get()").find());
        assertTrue(FOREIGN.matcher("import com.fluctlight.mc.society.Ecology;").find());
        assertTrue(FOREIGN.matcher("import com.fluctlight.mc.FluctlightConfig;").find());
        assertFalse(FOREIGN.matcher("import com.fluctlight.mc.core.mind.Sight;").find());
    }
}
