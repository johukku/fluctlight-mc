package com.fluctlight.mc.core.realm;

import com.fluctlight.mc.core.legion.NationId;

/**
 * A letter in which a village asks for help.
 *
 * @param id     stands on the letter as well; a copy of an answered letter is only paper
 * @param issuer under whose banner it was written, NONE for a free village
 * @param day    when
 * @param heard  who has taken the letter and promised to come, NONE as long as nobody has
 * @param due    the dawn on which a promise that nobody kept is broken; 0 as long as there is none
 */
public record ReliefCall(long id, NationId issuer, int day, NationId heard, int due) {
    public boolean isPromised() {
        return heard != NationId.NONE;
    }
}
