package com.fluctlight.mc.society;

import com.fluctlight.mc.core.legion.ForceBalance;
import com.fluctlight.mc.entity.legion.BattleBannerEntity;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.entity.legion.WarhorseEntity;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What the soldiers of one world have in common: where a battle is going on, who is charging, and the line of each
 * squad. Everyone enters themselves, and nothing is saved. Only the {@link #count} looks around, once in a while for a
 * whole squad.
 */
final class LegionField {
    private static final Map<ResourceKey<Level>, LegionField> WORLDS = new HashMap<>();

    private final ServerLevel level;
    private final BattleLease battles = new BattleLease();
    private final List<LegionConduct> chargers = new ArrayList<>();
    private final Map<UUID, LegionLine> lines = new HashMap<>();
    private final List<RetainerEntity> bearers = new ArrayList<>();
    private final List<BattleBannerEntity> grounded = new ArrayList<>();
    private long sweepAt;

    private LegionField(ServerLevel level) {
        this.level = level;
    }

    static LegionField of(ServerLevel level) {
        LegionField field = WORLDS.get(level.dimension());
        if (field == null || field.level != level) {
            field = new LegionField(level);
            WORLDS.put(level.dimension(), field);
        }
        return field;
    }

    static void clearLevel(ResourceKey<Level> dimension) {
        WORLDS.remove(dimension);
    }

    static void clearAll() {
        WORLDS.clear();
    }

    BattleLease battles() {
        return battles;
    }

    /** From now on others hear the hooves. */
    void rideOut(LegionConduct rider) {
        if (!chargers.contains(rider)) {
            chargers.add(rider);
        }
    }

    /** Those in the middle of a charge. A handful at most: whoever stands in their way looks through it every tick. */
    List<LegionConduct> chargers() {
        if (!chargers.isEmpty()) {
            chargers.removeIf(c -> !c.isCharging());
        }
        return chargers;
    }

    /** Those who hold a banner up, as far as they have reported. */
    List<RetainerEntity> bearers() {
        if (!bearers.isEmpty()) {
            bearers.removeIf(b -> !b.isAlive() || b.isRemoved() || b.level() != level || !b.carriesBanner());
        }
        return bearers;
    }

    /** The banners that nobody holds. */
    List<BattleBannerEntity> grounded() {
        if (!grounded.isEmpty()) {
            grounded.removeIf(b -> b.isRemoved() || b.level() != level);
        }
        return grounded;
    }

    /** So far up and down a hill it is still the same battle. */
    private static final double AREA_UP = 24.0;

    /**
     * Counts who fights around this place. Horses do not count, their riders do; a monster or a player only if it is
     * really after somebody here.
     *
     * @param foes is emptied, and holds everyone on the other side afterwards
     * @return how many there are on this side, whoever asks included
     */
    int count(LegionConduct who, double x, double z, List<LivingEntity> foes) {
        foes.clear();
        RetainerEntity soldier = who.soldier;
        int own = 1;
        AABB area = new AABB(x - ForceBalance.AREA, soldier.getY() - AREA_UP, z - ForceBalance.AREA,
                x + ForceBalance.AREA, soldier.getY() + AREA_UP, z + ForceBalance.AREA);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, e -> e != soldier && e.isAlive() && !(e instanceof WarhorseEntity))) {
            double dx = e.getX() - x;
            double dz = e.getZ() - z;
            if (dx * dx + dz * dz > ForceBalance.AREA * ForceBalance.AREA) {
                continue;
            }
            if (e instanceof RetainerEntity) {
                if (soldier.isAlliedTo(e)) {
                    own++;
                } else if (RealmTreaties.isOpposed(soldier, e)) {
                    foes.add(e);
                }
            } else if ((e instanceof Player || e instanceof Mob m && m.getTarget() != null && (m.getTarget() == soldier || soldier.isAlliedTo(m.getTarget())))
                    && who.isFoe(e)) {
                foes.add(e);
            }
        }
        return own;
    }

    /** The line of the squad with this id. */
    LegionLine lineOf(long most, long least, long now) {
        if (now >= sweepAt) {
            sweepAt = now + 200L;
            lines.values().removeIf(line -> line.isDeserted(now));
        }
        return lines.computeIfAbsent(new UUID(most, least), id -> new LegionLine(now));
    }
}
