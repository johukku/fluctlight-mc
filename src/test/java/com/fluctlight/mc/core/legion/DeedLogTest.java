package com.fluctlight.mc.core.legion;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeedLogTest {
    @Test
    void tellsTheLatestAndTheLatestOfASort() {
        DeedLog log = new DeedLog();
        assertNull(log.last());
        assertNull(log.last(Deed.REFUSED));
        log.add(Deed.REFUSED, "Mira", 0.2f, 10L);
        log.add(Deed.HEEDED, "", 0.7f, 20L);
        assertEquals(Deed.HEEDED, log.last().deed());
        assertEquals("Mira", log.last(Deed.REFUSED).about());
        assertEquals(0.2f, log.last(Deed.REFUSED).score());
        log.add(Deed.REFUSED, "Tam", 0.1f, 30L);
        assertEquals("Tam", log.last(Deed.REFUSED).about());
        log.add(Deed.ROUTED, 40L);
        assertEquals("", log.last().about());
        assertTrue(Float.isNaN(log.last().score()));
        assertEquals(40L, log.last().at());
    }

    @Test
    void oldDeedsMakeRoom() {
        DeedLog log = new DeedLog();
        log.add(Deed.SWORE, 1L);
        for (int i = 0; i < 20; i++) {
            log.add(Deed.CHARGED, 2L + i);
            assertEquals(2L + i, log.last().at());
        }
        assertNull(log.last(Deed.SWORE));
    }

    @Test
    void everyDeedCanBeTold() throws IOException {
        Set<String> keys = new HashSet<>();
        for (String language : new String[]{"en_us", "ja_jp"}) {
            String words = Files.readString(Path.of("src/main/resources/assets/flickermark/lang/" + language + ".json"));
            for (Deed deed : Deed.values()) {
                keys.add(deed.key());
                assertTrue(words.contains("\"commands.flickermark.fmark.trace." + deed.key() + "\""), language + " " + deed.key());
            }
        }
        assertEquals(Deed.values().length, keys.size());
    }
}
