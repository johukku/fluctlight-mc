package com.fluctlight.mc.society;

import com.fluctlight.mc.ai.body.BodyController;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.legion.BannerDuty;
import com.fluctlight.mc.core.legion.Deed;
import com.fluctlight.mc.core.mind.MindActionResult;
import com.fluctlight.mc.core.mind.PathLane;
import com.fluctlight.mc.core.social.Allegiance;
import com.fluctlight.mc.core.social.Collective;
import com.fluctlight.mc.core.social.CollectiveRole;
import com.fluctlight.mc.core.social.MoraleStance;
import com.fluctlight.mc.core.social.Opportunity;
import com.fluctlight.mc.entity.legion.BattleBannerEntity;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import net.minecraft.server.level.ServerLevel;

import java.util.UUID;

/**
 * The banner lies in the mud, and one of the squad goes to get it. Who does is settled on the board of the squad;
 * nobody orders it. That one puts its weapon away on the first step and has nothing to defend itself with until the
 * others close up around it.
 */
final class BannerErrand {
    /** Long enough for everyone in the line to have offered. */
    private static final long WINDOW = 10L;
    /** If it has not got there by then, someone else may try. */
    private static final long TERM = 160L;
    private static final double RUNS = 1.35;
    private static final long NEVER = Long.MIN_VALUE / 2;

    private final LegionConduct self;
    private final RetainerEntity soldier;
    private final BodyController body;

    private BattleBannerEntity goal;
    private long askedAt = NEVER;
    private long graspedAt = NEVER;

    BannerErrand(LegionConduct self) {
        this.self = self;
        soldier = self.soldier;
        body = self.body;
    }

    boolean isUnderWay() {
        return goal != null;
    }

    /** Asked in every pass of the goals: looks for a banner, offers itself, and says whether it is the one to go. */
    boolean wants(ServerLevel level, FluctlightState s, long now) {
        askedAt = now;
        Allegiance a = s.allegiance;
        BattleBannerEntity fallen = soldier.carriesBanner() || soldier.isPassenger() || self.isStaggered(now)
                || a.stance != MoraleStance.HOLDING && a.stance != MoraleStance.AVENGING
                ? null : WarBanners.fallenFor(soldier, new UUID(a.groupMost, a.groupLeast), now);
        Collective group = fallen == null ? null : SocietyDirector.of(level).groupOf(s);
        if (group == null) {
            giveUp(now);
            return false;
        }
        UUID own = soldier.getUUID();
        long most = own.getMostSignificantBits();
        long least = own.getLeastSignificantBits();
        UUID id = fallen.getUUID();
        Opportunity seat = group.board.open(CollectiveRole.BEARER, id.getMostSignificantBits(), id.getLeastSignificantBits(), 0,
                group.epoch(), now, WINDOW, TERM);
        if (seat == null || !seat.isHeldBy(most, least)) {
            giveUp(now);
            if (seat != null) {
                group.board.offer(seat, most, least, BannerDuty.aptitude(soldier.distanceTo(fallen), s.willTrait, s.x,
                        group.isLeader(most, least), soldier.legionClass().shoots()), group.epoch(), now);
            }
            return false;
        }
        if (goal != fallen) {
            goal = fallen;
            graspedAt = NEVER;
            self.dropBlow(now);
            soldier.stowArms();
            a.role = CollectiveRole.BEARER;
            self.deeds().add(Deed.RAN_FOR_BANNER, now);
        }
        return true;
    }

    /** One tick on the way there, or on its knees beside it. */
    void perform(ServerLevel level, long now) {
        body.spare(soldier.getTarget());
        body.combat().standDown();
        double dx = goal.getX() - soldier.getX();
        double dz = goal.getZ() - soldier.getZ();
        if (dx * dx + dz * dz > BannerDuty.GRASP * BannerDuty.GRASP || Math.abs(goal.getY() - soldier.getY()) > 2.0) {
            graspedAt = NEVER;
            self.kneel(false);
            if (body.walkTo(goal.getX(), goal.getY(), goal.getZ(), RUNS, 1.0, PathLane.URGENT, now) == MindActionResult.BLOCKED) {
                Collective group = SocietyDirector.of(level).groupOf(SocietyDirector.heart(soldier));
                if (group != null) {
                    group.board.close(CollectiveRole.BEARER); // no way there from here: the others shall offer again
                }
                giveUp(now);
            }
            return;
        }
        body.hold(now);
        self.turnTo(LegionConduct.yawOf(dx, dz), 20.0f);
        if (!goal.isDown(now)) {
            return; // is there before it has come down
        }
        if (graspedAt == NEVER) {
            graspedAt = now;
            self.kneel(true);
        }
        if (now - graspedAt >= BannerDuty.LIFT_TICKS / 2) {
            BattleBannerEntity taken = goal;
            goal = null;
            graspedAt = NEVER;
            self.kneel(false);
            if (taken.giveTo(soldier, now)) {
                self.deeds().add(Deed.RAISED_BANNER, now);
                Collective group = SocietyDirector.of(level).groupOf(SocietyDirector.heart(soldier));
                if (group != null) {
                    group.board.close(CollectiveRole.BEARER);
                }
            } else {
                soldier.takeArms();
            }
        }
    }

    /** Every tick. Something else has had its body for a while, or the banner is gone: the weapon comes back out. */
    void tend(long now) {
        if (goal != null && (goal.isRemoved() || now - askedAt > 10L)) {
            giveUp(now);
        }
    }

    void giveUp(long now) {
        if (goal != null) {
            goal = null;
            graspedAt = NEVER;
            self.kneel(false);
        }
        if (soldier.hasStowedArms()) {
            soldier.takeArms();
        }
    }
}
