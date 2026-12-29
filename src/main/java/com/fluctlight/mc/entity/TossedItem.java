package com.fluctlight.mc.entity;

import com.fluctlight.mc.ai.body.BodyController;
import com.fluctlight.mc.core.social.AidPolicy;
import com.fluctlight.mc.registry.ModEntities;
import com.fluctlight.mc.society.Ecology;
import com.fluctlight.mc.society.VillageToss;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * A potato, a bone, a stick: something a villager throws at a monster to distract it. It hurts nobody, makes nobody
 * angry, touches no block, and nobody can pick it up. Whoever is not a menace to the village it flies past.
 */
public final class TossedItem extends ThrowableItemProjectile {
    private static final int LIFE = 40;
    private static final double VILLAGE = 32.0;
    /** How far it flies in one tick. */
    private static final double SPEED = 0.87;
    private static final double DRAG = 0.99;
    private static final double GRAVITY = 0.03;
    private static final double HARDEST_TO_MOVE = 0.5;
    private static final double MAX_LEAD = 0.35;

    /** Those under way now, in all worlds: a handful at most. Server thread only. */
    private static final List<TossedItem> UNDER_WAY = new ArrayList<>();

    public TossedItem(EntityType<? extends TossedItem> type, Level level) {
        super(type, level);
    }

    private TossedItem(LivingEntity thrower, Level level) {
        super(ModEntities.TOSSED_ITEM.get(), thrower, level);
    }

    /**
     * Throws something at a foe.
     *
     * @param shown what it looks like; nothing is taken from this stack
     * @return what is flying now, or null if enough is in the air already
     */
    @Nullable
    public static TossedItem toss(ServerLevel level, LivingEntity thrower, LivingEntity foe, ItemStack shown) {
        if (!isTarget(foe) || !hasRoom(level, thrower)) {
            return null;
        }
        TossedItem item = new TossedItem(thrower, level);
        item.setItem(shown);
        item.aimAt(foe);
        if (!level.addFreshEntity(item)) {
            return null;
        }
        UNDER_WAY.add(item);
        return item;
    }

    /** Whether another one may fly here now. */
    public static boolean hasRoom(ServerLevel level, LivingEntity thrower) {
        UNDER_WAY.removeIf(Entity::isRemoved);
        int inWorld = 0;
        int inVillage = 0;
        for (TossedItem other : UNDER_WAY) {
            if (other.level() == level) {
                inWorld++;
                inVillage += other.distanceToSqr(thrower) <= VILLAGE * VILLAGE ? 1 : 0;
            }
        }
        return inWorld < AidPolicy.MAX_IN_DIMENSION && inVillage < AidPolicy.MAX_IN_VILLAGE;
    }

    public static void clearAll() {
        UNDER_WAY.clear();
    }

    /** Whether throwing something at this one makes sense, and is no provocation. */
    public static boolean isTarget(Entity e) {
        return e instanceof Mob mob && Ecology.isMenaceToVillage(mob) && !(mob instanceof EnderMan)
                && !(mob instanceof Creeper creeper && (creeper.isIgnited() || creeper.getSwellDir() > 0))
                && !mob.getType().is(Tags.EntityTypes.BOSSES) && resistance(mob) < HARDEST_TO_MOVE;
    }

    private static double resistance(LivingEntity e) {
        return e.getAttribute(Attributes.KNOCKBACK_RESISTANCE) == null ? 0.0 : e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
    }

    /** In a low arc to where the foe will be. The same arm for everyone. */
    private void aimAt(LivingEntity foe) {
        double dx = foe.getX() - getX();
        double dz = foe.getZ() - getZ();
        int ticks = flight(dx, dz);
        dx += Mth.clamp(foe.getX() - foe.xo, -MAX_LEAD, MAX_LEAD) * ticks;
        dz += Mth.clamp(foe.getZ() - foe.zo, -MAX_LEAD, MAX_LEAD) * ticks;
        ticks = flight(dx, dz);
        double way = (1.0 - Math.pow(DRAG, ticks)) / (1.0 - DRAG);
        double dy = foe.getY(0.6) - getY() + GRAVITY * ticks * (ticks - 1) * 0.5;
        Vec3 v = new Vec3(dx / way, dy / way, dz / way);
        shoot(v.x, v.y, v.z, (float) v.length(), 0.0f);
    }

    private static int flight(double dx, double dz) {
        return Math.max(1, Mth.ceil(Math.sqrt(dx * dx + dz * dz) / SPEED));
    }

    @Override
    protected Item getDefaultItem() {
        return Items.STICK;
    }

    @Override
    protected double getDefaultGravity() {
        return GRAVITY;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && !isRemoved() && tickCount >= LIFE) {
            vanish();
        }
    }

    // ---- What it hits ---------------------------------------------------------------------------------

    @Override
    protected boolean canHitEntity(Entity target) {
        return isTarget(target) && super.canHitEntity(target);
    }

    /** Without the vanilla part: that one lets things be deflected, rings bells, breaks pots and is heard by sculk. */
    @Override
    protected void onHit(HitResult result) {
        if (level().isClientSide || isRemoved()) {
            return;
        }
        if (result instanceof EntityHitResult hit) {
            onHitEntity(hit);
        } else if (result instanceof BlockHitResult hit) {
            onHitBlock(hit);
        }
        vanish();
    }

    /** No damage, not even of zero: that alone would turn the monster on the one who threw it. */
    @Override
    protected void onHitEntity(EntityHitResult result) {
        if (!(result.getEntity() instanceof Mob foe) || !isTarget(foe)) {
            return;
        }
        Entity thrower = getOwner();
        Vec3 from = thrower != null ? thrower.getEyePosition() : position().subtract(getDeltaMovement());
        if (!BodyController.of(foe).daze(from.x, from.y, from.z, level().getGameTime())) {
            return;
        }
        Vec3 v = getDeltaMovement();
        double speed = v.horizontalDistance();
        if (speed > 1e-3) {
            double push = AidPolicy.push(resistance(foe));
            foe.push(v.x / speed * push, 0.0, v.z / speed * push);
        }
        if (thrower instanceof Mob helper) {
            VillageToss.onHelped(helper, foe, level().getGameTime());
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
    }

    private void vanish() {
        if (level() instanceof ServerLevel server) {
            ItemStack item = getItem();
            if (!item.isEmpty()) {
                server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, item), getX(), getY(), getZ(), 6, 0.08, 0.08, 0.08, 0.05);
            }
            if (item.is(Items.CHARCOAL)) {
                server.sendParticles(ParticleTypes.CRIT, getX(), getY(), getZ(), 3, 0.05, 0.05, 0.05, 0.1);
            }
        }
        discard();
    }

    // ---- Leaves no trace ------------------------------------------------------------------------------

    /** Nothing that listens for vibrations learns who threw it. */
    @Override
    public void gameEvent(Holder<GameEvent> event, @Nullable Entity cause) {
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    public boolean mayInteract(Level level, BlockPos pos) {
        return false;
    }

    @Override
    public boolean mayBreak(Level level) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }
}
