package com.fluctlight.mc.core.realm;

import com.fluctlight.mc.core.legion.NationId;

/**
 * Something that really happened to a village.
 *
 * @param id     the event itself: two people who tell of the same event tell of the same id
 * @param nation who answers for it, NONE for a person who serves nobody
 * @param most   who did it, first half of the UUID
 * @param least  and the second half; both 0 if nobody knows
 * @param day    the day of the village on which it happened
 */
public record Incident(long id, IncidentKind kind, NationId nation, long most, long least, int day) {
    /** Whether this is the same thing told twice: the same event, or the same deed of the same one on the same day. */
    boolean isSameAs(Incident other) {
        return id == other.id || kind == other.kind && nation == other.nation && day == other.day
                && most == other.most && least == other.least;
    }
}
