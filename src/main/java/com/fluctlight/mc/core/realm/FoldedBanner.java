package com.fluctlight.mc.core.realm;

import com.fluctlight.mc.core.legion.NationId;

/**
 * The old banner of a village that has let go of its nation in peace.
 *
 * @param serial which one of all; there is only one cloth with this number
 * @param due    it still hangs over the foot of the mast, and nobody has been handed it yet
 */
public record FoldedBanner(long serial, NationId nation, boolean due) {
}
