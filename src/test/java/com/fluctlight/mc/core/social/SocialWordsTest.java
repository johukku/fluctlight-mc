package com.fluctlight.mc.core.social;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/** The lab view names every group, role and stance there is, in both languages; and their ids are their ordinals. */
class SocialWordsTest {
    @Test
    void everythingHasAName() throws IOException {
        for (String language : new String[]{"en_us", "ja_jp"}) {
            String lang = Files.readString(Path.of("src/main/resources/assets/flickermark/lang/" + language + ".json"));
            for (CollectiveKind k : CollectiveKind.values()) {
                assertNamed(lang, "kind", k);
            }
            for (CollectiveRole r : CollectiveRole.values()) {
                assertNamed(lang, "role", r);
                assertEquals(r.ordinal(), r.id());
            }
            for (MoraleStance s : MoraleStance.values()) {
                assertNamed(lang, "stance", s);
                assertEquals(s.ordinal(), s.id());
            }
            for (String key : new String[]{"group", "group_stance", "hunger"}) {
                assertTrue(lang.contains("\"hud.flickermark.social." + key + "\""), language + " " + key);
            }
        }
    }

    private static void assertNamed(String lang, String what, Enum<?> value) {
        String key = "\"hud.flickermark.social." + what + "." + value.name().toLowerCase(Locale.ROOT) + "\"";
        assertTrue(lang.contains(key), key);
    }
}
