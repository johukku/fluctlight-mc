package com.fluctlight.mc.society;

import com.fluctlight.mc.core.legion.BattleRelief;
import com.fluctlight.mc.core.legion.ForceBalance;
import com.fluctlight.mc.entity.legion.BattleBannerEntity;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.entity.legion.WarhorseEntity;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What the soldiers of one world have in common: where a battle is going on, who is charging, and the line of each
 * squad. Everyone enters themselves, and nothing is saved. Only the roll is called now and then: one look at everybody for
 * all squads together, however many there are.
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

    /** From one roll call to the next, unless somebody has joined in between. */
    private static final long ROLL_EVERY = 20L;
    /** A roll this old says nothing about how many there are now. */
    private static final long ROLL_IS_GOOD_FOR = 100L;
    private static final long NEVER = Long.MIN_VALUE / 2;
    /** Everyone who serves a realm, as of the last roll call. Some may have fallen since. */
    private final List<RetainerEntity> soldiers = new ArrayList<>();
    /** Players, and whoever else was after somebody then. */
    private final List<LivingEntity> others = new ArrayList<>();
    private long rolledAt = NEVER;
    private boolean newcomers;
    /** How many of the soldiers have a mind to fight with. */
    private int active;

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

    /** Somebody has come: whoever counts next looks again. */
    void expect() {
        newcomers = true;
    }

    private void callRoll() {
        long now = level.getGameTime();
        if (now == rolledAt || !newcomers && now > rolledAt && now - rolledAt < ROLL_EVERY) {
            return;
        }
        rolledAt = now;
        newcomers = false;
        soldiers.clear();
        others.clear();
        active = 0;
        for (Entity e : level.getAllEntities()) {
            if (!(e instanceof LivingEntity living) || !living.isAlive() || e instanceof WarhorseEntity) {
                continue;
            }
            if (e instanceof RetainerEntity soldier) {
                soldiers.add(soldier);
                active += soldier.isNoAi() ? 0 : 1;
            } else if (e instanceof Player || e instanceof Mob m && m.getTarget() != null) {
                others.add(living);
            }
        }
    }

    /** How many soldiers there are in all worlds together, as far as anyone has counted lately. */
    static int underArms() {
        int sum = 0;
        for (LegionField field : WORLDS.values()) {
            sum += field.level.getGameTime() - field.rolledAt <= ROLL_IS_GOOD_FOR ? field.active : 0;
        }
        return sum;
    }

    /** Whether so many fight here that nobody waits until the enemy comes into sight. */
    boolean isGreatBattle() {
        callRoll();
        return BattleRelief.isGreatBattle(active);
    }

    /** The nearest enemy soldier within this distance, seen or not. Null if there is none. */
    RetainerEntity nearestOpponent(RetainerEntity soldier, double within) {
        callRoll();
        RetainerEntity best = null;
        double nearest = within * within;
        for (int i = 0; i < soldiers.size(); i++) {
            RetainerEntity other = soldiers.get(i);
            double d = other.distanceToSqr(soldier);
            if (d < nearest && isHere(other) && soldier.canAttack(other) && RealmTreaties.isHostile(soldier, other)) {
                nearest = d;
                best = other;
            }
        }
        return best;
    }

    private boolean isHere(LivingEntity e) {
        return e.isAlive() && !e.isRemoved() && e.level() == level;
    }

    /** So far up and down a hill it is still the same battle. */
    private static final double AREA_UP = 24.0;

    /**
     * @param own    how many there are on this side, whoever asks included
     * @param riders how many of those sit on a horse
     */
    record Count(int own, int riders) {
    }

    /**
     * Counts who fights around this place. Horses do not count, their riders do; a monster or a player only if it is
     * really after somebody here.
     *
     * @param foes is emptied, and holds everyone on the other side afterwards
     */
    Count count(LegionConduct who, double x, double z, List<LivingEntity> foes) {
        callRoll();
        foes.clear();
        RetainerEntity soldier = who.soldier;
        int own = 1;
        int riders = soldier.steed() != null ? 1 : 0;
        for (int i = 0; i < soldiers.size(); i++) {
            RetainerEntity e = soldiers.get(i);
            if (e == soldier || !isNear(e, x, soldier.getY(), z)) {
                continue;
            }
            if (soldier.isAlliedTo(e)) {
                own++;
                riders += e.steed() != null ? 1 : 0;
            } else if (RealmTreaties.isOpposed(soldier, e)) {
                foes.add(e);
            }
        }
        for (int i = 0; i < others.size(); i++) {
            LivingEntity e = others.get(i);
            if (isNear(e, x, soldier.getY(), z)
                    && (e instanceof Player || e instanceof Mob m && m.getTarget() != null && (m.getTarget() == soldier || soldier.isAlliedTo(m.getTarget())))
                    && who.isFoe(e)) {
                foes.add(e);
            }
        }
        return new Count(own, riders);
    }

    private boolean isNear(LivingEntity e, double x, double y, double z) {
        double dx = e.getX() - x;
        double dz = e.getZ() - z;
        return dx * dx + dz * dz <= ForceBalance.AREA * ForceBalance.AREA && Math.abs(e.getY() - y) <= AREA_UP && isHere(e);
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
