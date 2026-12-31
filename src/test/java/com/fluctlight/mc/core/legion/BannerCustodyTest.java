package com.fluctlight.mc.core.legion;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BannerCustodyTest {
    private static UUID id(int n) {
        return new UUID(7L, n);
    }

    /** Whatever is tried, and by whomever: there is one keeper, and whoever held it before holds nothing. */
    @Test
    void thereIsExactlyOneKeeper() {
        Random random = new Random(1L);
        BannerCustody book = new BannerCustody();
        UUID banner = id(1000);
        List<UUID> people = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            people.add(id(i));
        }
        UUID keeper = people.getFirst();
        int count = book.found(banner, keeper);
        assertEquals(1, count);
        for (int step = 0; step < 5000; step++) {
            UUID from = people.get(random.nextInt(people.size()));
            UUID to = people.get(random.nextInt(people.size()));
            int next = book.pass(banner, from, to);
            if (from.equals(keeper) && !to.equals(from)) {
                assertEquals(count + 1, next);
                keeper = to;
                count = next;
            } else {
                assertEquals(BannerCustody.REFUSED, next, "somebody gave away what was not theirs");
            }
            int holders = 0;
            for (UUID who : people) {
                holders += book.isKeptBy(banner, who) ? 1 : 0;
            }
            assertEquals(1, holders);
            assertTrue(book.isKeptBy(banner, keeper));
        }
        assertEquals(1, book.size());
    }

    @Test
    void nobodyFoundsTheSameBannerTwice() {
        BannerCustody book = new BannerCustody();
        assertEquals(1, book.found(id(1), id(2)));
        assertEquals(BannerCustody.REFUSED, book.found(id(1), id(3)));
        assertTrue(book.isKeptBy(id(1), id(2)));
    }

    @Test
    void whoeverComesBackWithAnOldStoryHoldsNothing() {
        BannerCustody book = new BannerCustody();
        UUID banner = id(1);
        UUID soldier = id(2);
        UUID mud = id(3);
        UUID comrade = id(4);
        int first = book.found(banner, soldier);
        int second = book.pass(banner, soldier, mud);
        int third = book.pass(banner, mud, comrade);
        assertFalse(book.admit(banner, soldier, first), "out of a chunk from before");
        assertFalse(book.admit(banner, mud, second), "it was picked up since");
        assertFalse(book.admit(banner, id(5), third), "a copy with another name");
        assertTrue(book.admit(banner, comrade, third), "loaded again");
        assertTrue(book.isKeptBy(banner, comrade));
    }

    /** The world stopped after a chunk was written and before the book was. */
    @Test
    void theNewerStoryIsBelievedAfterACrash() {
        BannerCustody book = new BannerCustody();
        UUID banner = id(1);
        book.found(banner, id(2));
        assertTrue(book.admit(banner, id(3), 2));
        assertTrue(book.isKeptBy(banner, id(3)));
        assertFalse(book.admit(banner, id(2), 1), "the one before turns up later");
        // Without any book at all the first one is believed
        assertTrue(new BannerCustody().admit(banner, id(4), 9));
    }

    @Test
    void onlyItsKeeperTakesItOutOfTheWorld() {
        BannerCustody book = new BannerCustody();
        book.found(id(1), id(2));
        assertFalse(book.retire(id(1), id(3)));
        assertEquals(1, book.size());
        assertTrue(book.retire(id(1), id(2)));
        assertEquals(0, book.size());
        assertFalse(book.retire(id(1), id(2)));
        assertEquals(BannerCustody.REFUSED, book.pass(id(1), id(2), id(3)));
    }
}
