package com.fluctlight.mc.entity.legion;

import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.legion.TreatyLedger;
import com.fluctlight.mc.core.social.Allegiance;
import com.fluctlight.mc.core.social.MoraleStance;
import com.fluctlight.mc.society.RealmTreaties;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

/** What soldiers and warhorses of one side are to each other's bodies. */
final class Comrades {
    /** Closer than this two of them are one heap, and have to come apart whatever the drill says. */
    private static final double HEAP_SQ = 0.3 * 0.3;

    private Comrades() {
    }

    /** Whether the other one is a soldier or a horse of the same nation, or of an allied one. The same from both sides. */
    static boolean onSameSide(NationId own, Entity other) {
        NationId theirs;
        if (other instanceof RetainerEntity soldier) {
            theirs = soldier.nation();
        } else if (other instanceof WarhorseEntity horse) {
            theirs = horse.nation();
        } else {
            return false;
        }
        return own != NationId.NONE && RealmTreaties.ledger().between(own, theirs) == TreatyLedger.Stance.ALLIED;
    }

    /**
     * Whether the two pass each other without a shove. The places in a formation keep them apart as it is, and in a
     * crowd it is the shoving among friends that costs the most. Nobody jostles a rider of its own side either.
     */
    static boolean makeRoom(Mob self, NationId own, Entity other) {
        if (!onSameSide(own, other)) {
            return false;
        }
        if (self.isPassenger() || self.isVehicle() || other.isPassenger() || other.isVehicle()) {
            return true;
        }
        if (!(self instanceof RetainerEntity) || !(other instanceof RetainerEntity mate)) {
            return false;
        }
        double dx = self.getX() - mate.getX();
        double dz = self.getZ() - mate.getZ();
        if (dx * dx + dz * dz < HEAP_SQ) {
            return false;
        }
        Allegiance mine = self.getData(FluctlightAttachments.FLUCTLIGHT).allegiance;
        Allegiance theirs = mate.getData(FluctlightAttachments.FLUCTLIGHT).allegiance;
        return mine.sharesGroupWith(theirs) && mine.stance == MoraleStance.HOLDING && theirs.stance == MoraleStance.HOLDING;
    }
}
