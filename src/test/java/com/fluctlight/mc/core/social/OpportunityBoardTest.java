package com.fluctlight.mc.core.social;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class OpportunityBoardTest {
    private static final int EPOCH = 1;
    private final OpportunityBoard board = new OpportunityBoard();

    private Opportunity sentinel(int seat, long now) {
        return board.open(CollectiveRole.SENTINEL, 0L, 0L, seat, EPOCH, now, 20L, 100L);
    }

    @Test
    void whoGetsItDoesNotDependOnTheOrderOfAsking() {
        float[] aptitude = {0.3f, 0.9f, 0.5f, 0.9f, 0.1f};
        for (int seed = 0; seed < 50; seed++) {
            OpportunityBoard b = new OpportunityBoard();
            Opportunity o = b.open(CollectiveRole.GUARDIAN, 7L, 7L, 0, EPOCH, 0L, 20L, 100L);
            List<Integer> order = new ArrayList<>(List.of(0, 1, 2, 3, 4));
            Collections.shuffle(order, new Random(seed));
            long now = 0L;
            for (int m : order) {
                b.offer(o, m + 1, m + 1, aptitude[m], EPOCH, now++);
                assertFalse(o.isTaken(), "everyone gets the time to answer");
            }
            assertSame(o, b.heldBy(2L, 2L, 20L), "the best; among equals the same one every time");
        }
    }

    @Test
    void theSameDutyIsOpenedOnce() {
        Opportunity first = sentinel(0, 0L);
        assertSame(first, sentinel(0, 5L));
        assertNotSame(first, sentinel(1, 5L));
        assertNotSame(first, board.open(CollectiveRole.GUARDIAN, 7L, 7L, 0, EPOCH, 5L, 20L, 100L));
    }

    @Test
    void whatIsDeclinedOrGivenBackIsOpenAgain() {
        Opportunity o = sentinel(0, 0L);
        board.offer(o, 1L, 1L, 0.9f, EPOCH, 0L);
        board.offer(o, 2L, 2L, 0.5f, EPOCH, 0L);
        assertSame(o, board.heldBy(1L, 1L, 20L));
        board.offer(o, 3L, 3L, 5.0f, EPOCH, 21L);
        assertTrue(o.isHeldBy(1L, 1L), "a taken duty is not taken away");

        board.decline(o, 1L, 1L);
        assertFalse(o.isTaken());
        board.offer(o, 2L, 2L, 0.5f, EPOCH, 22L);
        assertTrue(o.isHeldBy(2L, 2L));
        board.releaseAll(2L, 2L);
        assertFalse(o.isTaken());
        assertEquals(0, board.countTaken(CollectiveRole.SENTINEL, 23L));
    }

    @Test
    void anOfferCanBeWithdrawnBeforeItIsDecided() {
        Opportunity o = sentinel(0, 0L);
        board.offer(o, 1L, 1L, 0.9f, EPOCH, 0L);
        board.decline(o, 1L, 1L);
        board.offer(o, 2L, 2L, 0.5f, EPOCH, 1L);
        assertNull(board.heldBy(1L, 1L, 20L));
        assertTrue(o.isHeldBy(2L, 2L));
    }

    @Test
    void oneWhoHoldsADutyIsGivenNoSecond() {
        Opportunity a = sentinel(0, 0L);
        board.offer(a, 1L, 1L, 0.9f, EPOCH, 0L);
        assertSame(a, board.heldBy(1L, 1L, 20L));
        Opportunity b = sentinel(1, 20L);
        board.offer(b, 1L, 1L, 0.9f, EPOCH, 21L);
        assertSame(a, board.heldBy(1L, 1L, 60L));
        assertFalse(b.isTaken());
    }

    /** A herd of nine has two seats for its watch, and everyone who is not on duty offers itself for both. */
    @Test
    void twoSeatsDecidedAtTheSameTimeGoToTwoMembers() {
        Opportunity a = sentinel(0, 0L);
        Opportunity b = sentinel(1, 0L);
        for (long now = 0L; now <= 80L; now += 5L) {
            for (long m = 1L; m <= 3L; m++) {
                if (board.heldBy(m, m, now) == null) {
                    board.offer(a, m, m, 1.0f - 0.1f * m, EPOCH, now);
                    board.offer(b, m, m, 1.0f - 0.1f * m, EPOCH, now);
                }
                assertFalse(a.isHeldBy(m, m) && b.isHeldBy(m, m), "member " + m + " holds both seats at " + now);
            }
        }
        assertEquals(2, board.countTaken(CollectiveRole.SENTINEL, 80L));
    }

    @Test
    void aHeldSeatKeepsItsNumber() {
        for (int seat = 0; seat < 3; seat++) {
            Opportunity o = sentinel(seat, 0L);
            board.offer(o, seat + 1L, 1L, 0.5f, EPOCH, 0L);
        }
        board.releaseAll(1L, 1L);
        for (int seat = 1; seat < 3; seat++) {
            Opportunity held = board.heldBy(seat + 1L, 1L, 20L);
            assertEquals(seat, board.seatOf(held));
            assertSame(held, sentinel(seat, 20L));
        }
    }

    @Test
    void aDutyLapsesByItself() {
        Opportunity o = sentinel(0, 0L);
        board.offer(o, 1L, 1L, 0.9f, EPOCH, 0L);
        assertNotNull(board.heldBy(1L, 1L, 119L));
        assertNull(board.heldBy(1L, 1L, 120L));
        Opportunity next = sentinel(0, 120L);
        assertFalse(next.isTaken());
        assertEquals(240L, next.expiresAt());
    }

    @Test
    void whatBelongsToAnotherEpochIsIgnored() {
        Opportunity o = sentinel(0, 0L);
        board.offer(o, 1L, 1L, 0.9f, EPOCH + 1, 0L);
        assertNull(board.heldBy(1L, 1L, 30L));
        assertNotSame(o, board.open(CollectiveRole.SENTINEL, 0L, 0L, 0, EPOCH + 1, 30L, 20L, 100L));
    }

    @Test
    void thereIsAnEndToWhatAGroupCanDoAtOnce() {
        int opened = 0;
        while (opened < 100 && board.open(CollectiveRole.GUARDIAN, opened + 1, 0L, 0, EPOCH, 0L, 0L, 100L) != null) {
            opened++;
        }
        assertTrue(opened >= 4 && opened < 100);
        board.close(CollectiveRole.GUARDIAN);
        assertNotNull(sentinel(0, 0L));
    }
}
