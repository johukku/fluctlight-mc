package com.fluctlight.mc.entity.legion;

import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.legion.RelationPolicy;
import com.fluctlight.mc.registry.ModEntities;
import com.fluctlight.mc.society.RealmTreaties;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** A bolt that remembers under which treaty it was shot, and falls down harmless if that no longer holds. */
public class RealmBolt extends AbstractArrow {
    private static final double DAMAGE = 6.0;
    private static final double DRAG = 0.99;
    private static final double GRAVITY = 0.05;
    /** How far ahead of a runner it is aimed at most. */
    private static final double LEAD_AT_MOST = 8.0;
    private static final int AIM_STEPS = 4;
    /** A volley leaves many in the ground; they do not stay as long as a player's arrows. */
    private static final int IN_GROUND_FOR = 200;

    private static final String TAG_REVISION = "TreatyRevision";
    private static final String TAG_NATION = "Nation";
    private static final String TAG_SPENT = "Spent";

    private static final EntityDataAccessor<Boolean> HELD = SynchedEntityData.defineId(RealmBolt.class, EntityDataSerializers.BOOLEAN);

    private int orderedRevision;
    private NationId nation = NationId.NONE;
    /** It met a shield, or someone it must not harm. From then on it is a stick that falls. */
    private boolean spent;

    public RealmBolt(EntityType<? extends RealmBolt> type, Level level) {
        super(type, level);
        pickup = Pickup.DISALLOWED;
    }

    /** Shoots one from the hands of a soldier at someone, and adds it to the world. */
    public static RealmBolt shoot(RetainerEntity shooter, LivingEntity target, float velocity, float inaccuracy) {
        RealmBolt bolt = new RealmBolt(ModEntities.REALM_BOLT.get(), shooter.level());
        bolt.setOwner(shooter);
        bolt.nation = shooter.nation();
        bolt.orderedRevision = RealmTreaties.ledger().revision();
        Vec3 from = new Vec3(shooter.getX(), shooter.getEyeY() - 0.1, shooter.getZ());
        bolt.setPos(from);
        Vec3 aim = aim(new Vec3(target.getX(), target.getY(0.5), target.getZ()).subtract(from), motionOf(target), velocity);
        bolt.shoot(aim.x, aim.y, aim.z, velocity, inaccuracy);
        shooter.level().addFreshEntity(bolt);
        return bolt;
    }

    /** What the target really covered in its last tick. The motion of a mob in vanilla is not that. */
    private static Vec3 motionOf(LivingEntity target) {
        Entity mover = target.getRootVehicle();
        Vec3 motion = mover instanceof Player || target instanceof Player ? target.getKnownMovement()
                : new Vec3(mover.getX() - mover.xo, 0.0, mover.getZ() - mover.zo);
        return motion.horizontalDistanceSqr() > 1.0 ? Vec3.ZERO : new Vec3(motion.x, 0.0, motion.z);
    }

    /**
     * Where to point so that the bolt comes down on the target: gravity and drag are those of an arrow, counted tick
     * by tick as the arrow does it.
     *
     * @param to     from the string to the target
     * @param motion blocks per tick
     */
    static Vec3 aim(Vec3 to, Vec3 motion, double velocity) {
        Vec3 aim = to;
        for (int i = 0; i < AIM_STEPS; i++) {
            // Sum of what is left of the first speed in each tick: (1 - drag^n) / (1 - drag)
            double way = Math.min(aim.length() / Math.max(velocity, 0.1), 0.95 / (1.0 - DRAG));
            double ticks = Math.log(1.0 - way * (1.0 - DRAG)) / Math.log(DRAG);
            // Too far for this string: as high as it carries, and no higher
            double sinks = Math.min(GRAVITY * (ticks - way) / (1.0 - DRAG), Math.max(1.0, to.horizontalDistance()));
            Vec3 lead = motion.scale(ticks);
            if (lead.lengthSqr() > LEAD_AT_MOST * LEAD_AT_MOST) {
                lead = lead.normalize().scale(LEAD_AT_MOST);
            }
            aim = to.add(lead.x, sinks, lead.z);
        }
        return aim;
    }

    // ---- Whom it meets --------------------------------------------------------------------------------

    /** It flies past its own side and past everything that is not alive: nobody shoots a hole into a painting. */
    @Override
    protected boolean canHitEntity(Entity target) {
        if (spent || !(target instanceof LivingEntity living) || target instanceof ArmorStand || !super.canHitEntity(target)) {
            return false;
        }
        Entity shooter = getOwner();
        if (shooter != null && (target == shooter || target.isPassengerOfSameVehicle(shooter))) {
            return false;
        }
        return nation == NationId.NONE || nation != RealmTreaties.nationOf(living);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        if (level().isClientSide) {
            return; // what it does is up to the server; a client only knows that it flies
        }
        if (!(result.getEntity() instanceof LivingEntity target)
                || !RelationPolicy.mayHarm(orderedRevision, RealmTreaties.ledger().revision(), relationTo(target))) {
            fallDown();
            return;
        }
        // Vanilla multiplies by the speed and rounds up; at every distance the same wound shall come out
        setBaseDamage((DAMAGE - 0.01) / Math.max(0.05, getDeltaMovement().length()));
        super.onHitEntity(result);
        spent = true; // thrown back by a shield it hurts nobody else, however close they stand
    }

    /** Asked anew at the moment of the hit. If the shooter is gone, its nation answers in its place. */
    private RelationPolicy.Relation relationTo(LivingEntity target) {
        if (getOwner() instanceof Mob shooter && shooter.level() == level()) {
            return RealmTreaties.relation(shooter, target);
        }
        RelationPolicy.Kind kind = target instanceof Player ? RelationPolicy.Kind.PLAYER
                : target instanceof AbstractVillager || target instanceof IronGolem ? RelationPolicy.Kind.CIVILIAN
                : target instanceof RetainerEntity || target instanceof WarhorseEntity ? RelationPolicy.Kind.SOLDIER
                : target instanceof Enemy ? RelationPolicy.Kind.MONSTER : RelationPolicy.Kind.BEAST;
        return RelationPolicy.of(RealmTreaties.ledger(), nation, RealmTreaties.nationOf(target), kind, 0.0f, false);
    }

    private void fallDown() {
        spent = true;
        setDeltaMovement(getDeltaMovement().multiply(-0.02, 0.0, -0.02));
        hasImpulse = true;
    }

    /** Whether it has done all it could, and is only falling now. */
    public boolean isSpent() {
        return spent;
    }

    // ---- The rest -------------------------------------------------------------------------------------

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HELD, false);
    }

    /** In the air for as long as a picture takes, see {@link Stillness}. */
    @Override
    public void tick() {
        if (!level().isClientSide) {
            boolean still = Stillness.holds(this);
            if (still != entityData.get(HELD)) {
                entityData.set(HELD, still);
            }
        }
        if (!entityData.get(HELD)) {
            super.tick();
        }
    }

    @Override
    protected double getDefaultGravity() {
        return GRAVITY;
    }

    @Override
    protected void tickDespawn() {
        if (inGroundTime >= IN_GROUND_FOR) {
            discard();
        } else {
            super.tickDespawn();
        }
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(Items.ARROW);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt(TAG_REVISION, orderedRevision);
        tag.putString(TAG_NATION, nation.key());
        tag.putBoolean(TAG_SPENT, spent);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        orderedRevision = tag.getInt(TAG_REVISION);
        nation = NationId.fromKey(tag.getString(TAG_NATION));
        spent = tag.getBoolean(TAG_SPENT);
    }
}
