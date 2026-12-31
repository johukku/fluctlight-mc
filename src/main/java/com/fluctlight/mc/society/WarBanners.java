package com.fluctlight.mc.society;

import com.fluctlight.mc.core.legion.BannerDuty;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.entity.legion.BattleBannerEntity;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

import java.util.List;
import java.util.UUID;

/**
 * Where the great banners are, as far as those around them can tell. Every banner reports itself, in someone's hands
 * or not; nothing here searches for them.
 */
public final class WarBanners {
    private WarBanners() {
    }

    public static void report(RetainerEntity bearer) {
        List<RetainerEntity> bearers = LegionField.of((ServerLevel) bearer.level()).bearers();
        if (!bearers.contains(bearer)) {
            bearers.add(bearer);
        }
    }

    public static void report(BattleBannerEntity banner) {
        List<BattleBannerEntity> grounded = LegionField.of((ServerLevel) banner.level()).grounded();
        if (!grounded.contains(banner)) {
            grounded.add(banner);
        }
    }

    /** Whether a banner of its own nation stands within sight, in someone's hands or in the ground. */
    public static boolean isNear(Mob mob) {
        if (!(mob instanceof RetainerEntity soldier) || !(mob.level() instanceof ServerLevel level) || soldier.nation() == NationId.NONE) {
            return false;
        }
        LegionField field = LegionField.of(level);
        for (RetainerEntity bearer : field.bearers()) {
            if (bearer.bannerNation() == soldier.nation() && bearer.nation() == soldier.nation() && isWithinRally(soldier, bearer)) {
                return true;
            }
        }
        for (BattleBannerEntity banner : field.grounded()) {
            if (banner.isPlanted() && banner.nation() == soldier.nation() && isWithinRally(soldier, banner)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isWithinRally(Entity who, Entity banner) {
        return BannerDuty.isWithinRally(banner.getX() - who.getX(), banner.getY() - who.getY(), banner.getZ() - who.getZ());
    }

    /** The nearest one that lies on the ground or is about to, and that this one's squad may pick up. Null if there is none. */
    static BattleBannerEntity fallenFor(RetainerEntity soldier, UUID squad, long now) {
        BattleBannerEntity best = null;
        double nearest = BannerDuty.CALL_RADIUS * BannerDuty.CALL_RADIUS;
        for (BattleBannerEntity banner : LegionField.of((ServerLevel) soldier.level()).grounded()) {
            long age = banner.fallAge(now);
            double d = banner.distanceToSqr(soldier);
            if (d < nearest && !banner.isPlanted() && banner.nation() == soldier.nation() && BannerDuty.isFor(squad.equals(banner.squad()), age)
                    && !(soldier.getUUID().equals(banner.lastBearer()) && age < BannerDuty.LET_GO_FOR)) {
                nearest = d;
                best = banner;
            }
        }
        return best;
    }

    /** The bearer nearest to a place, or null. */
    public static RetainerEntity bearerNear(ServerLevel level, double x, double y, double z, double within) {
        RetainerEntity best = null;
        double nearest = within * within;
        for (RetainerEntity bearer : LegionField.of(level).bearers()) {
            double d = bearer.distanceToSqr(x, y, z);
            if (d < nearest) {
                nearest = d;
                best = bearer;
            }
        }
        return best;
    }
}
