package com.fluctlight.mc.entity.legion;

import com.fluctlight.mc.ai.body.Cortex;
import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.legion.CavalryCharge;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.legion.RelationPolicy;
import com.fluctlight.mc.core.social.SoulSurge;
import com.fluctlight.mc.registry.ModSounds;
import com.fluctlight.mc.society.RealmTreaties;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * A white warhorse. Not a vanilla horse on purpose: nobody tames it, breeds it or opens its saddle bags, and nothing
 * but its rider and its own heart moves its legs.
 */
public class WarhorseEntity extends PathfinderMob {
    public enum Gait { STAND, WALK, TROT, GALLOP, REAR }

    private static final EntityDataAccessor<Byte> NATION = SynchedEntityData.defineId(WarhorseEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> GAIT = SynchedEntityData.defineId(WarhorseEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> MUD = SynchedEntityData.defineId(WarhorseEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> GUARDING = SynchedEntityData.defineId(WarhorseEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> HELD = SynchedEntityData.defineId(WarhorseEntity.class, EntityDataSerializers.BOOLEAN);

    /** Whoever leads it has to say so every tick; one lost tick is forgiven. */
    private static final long LEASE = 2L;
    private static final double GATHER = 0.02;
    private static final double BRAKE = 0.05;
    /** A jump further than this in one tick was no gallop but a teleport. */
    private static final double NO_STEP = 1.5;
    private static final double IN_SHALLOWS = 0.6;
    private static final double SWIMMING_DEPTH = 0.9;
    private static final float HEAD_LEADS = 25.0f;
    private static final float HEAD_TURN = 6.0f;

    private static final double WALKS = 0.02;
    private static final double TROTS = 0.12;
    private static final double GALLOPS = 0.34;
    private static final double GAIT_SETTLES = 0.4;

    private static final long REAR_TICKS = 24L;
    private static final double FORELEGS = 3.0;
    private static final long GUARD_TICKS = 600L;
    /** A rider who dies so soon after leaving the saddle was thrown out of it. */
    private static final long JUST_PARTED = 100L;
    private static final double STILL_THERE_SQ = 16.0 * 16.0;
    private static final double SEEN_FROM = 160.0;

    // Where in a stride the hooves come down. The gallop is the three-beat drum one knows it by
    private static final double[] FOUR_BEATS = {0.0, 0.25, 0.5, 0.75};
    private static final double[] TWO_BEATS = {0.0, 0.5};
    private static final double[] THREE_BEATS = {0.0, 1.0 / 3.0, 0.5};

    private static final String TAG_NATION = "Nation";
    private static final String TAG_MUD = "Mud";
    private static final String TAG_GUARD_UNTIL = "GuardUntil";
    private static final String TAG_GUARD_X = "GuardX";
    private static final String TAG_GUARD_Y = "GuardY";
    private static final String TAG_GUARD_Z = "GuardZ";

    private final LaneSurvey lane = new LaneSurvey(this);
    private float reinYaw;
    private double reinPace;
    private long reinedAt = Long.MIN_VALUE / 2;
    /** The speed it carries through a gallop, before walls have their say. */
    private double momentum;
    private double pace;
    private float impact;
    /** The pace without its jitter: a gait does not change for one short tick. */
    private double steadyPace;
    private double stride;
    private long rearUntil = Long.MIN_VALUE / 2;

    private float mud;
    private boolean settled;
    private long nextWeatheringAt;
    private double weatheredX;
    private double weatheredZ;

    /** Who sits in the saddle, or did a moment ago. */
    private RetainerEntity rider;
    private long riddenAt;
    private Vec3 guardPlace = Vec3.ZERO;
    private long guardUntil;
    /** Whom it saw strike its rider down. Forgotten when the world is saved. */
    private LivingEntity slayer;

    public WarhorseEntity(EntityType<? extends WarhorseEntity> type, Level level) {
        super(type, level);
        moveControl = new SteedMoveControl(this);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.STEP_HEIGHT, 1.1)
                .add(Attributes.ATTACK_KNOCKBACK, 1.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5)
                .add(Attributes.SAFE_FALL_DISTANCE, 6.0)
                .add(Attributes.FALL_DAMAGE_MULTIPLIER, 0.5)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    /** With a rider in the saddle none of these has a say in the legs. */
    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new RiderlessVigil(this));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0f));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(NATION, NationId.CANDELIS.id());
        builder.define(GAIT, (byte) 0);
        builder.define(MUD, (byte) 0);
        builder.define(GUARDING, false);
        builder.define(HELD, false);
    }

    public NationId nation() {
        return NationId.fromId(entityData.get(NATION));
    }

    public void setNation(NationId nation) {
        entityData.set(NATION, nation.id());
        if (!level().isClientSide) {
            getData(FluctlightAttachments.FLUCTLIGHT).civic.setPatron(nation.key());
        }
    }

    public Gait gait() {
        return Gait.values()[entityData.get(GAIT)];
    }

    /** The horse finds its gait by itself, from how fast it really goes. */
    public void setGait(Gait gait) {
        entityData.set(GAIT, (byte) gait.ordinal());
    }

    public float mudLevel() {
        return entityData.get(MUD) / 100.0f;
    }

    public void setMudLevel(float level) {
        mud = Math.max(0.0f, Math.min(1.0f, level));
        entityData.set(MUD, (byte) Math.round(mud * 100.0f));
    }

    /** Stands over its fallen rider and lets no enemy near. */
    public boolean isGuarding() {
        return entityData.get(GUARDING);
    }

    // ---- In the hands of its rider --------------------------------------------------------------------

    /**
     * Rides on for this tick; call it every tick. The horse gathers speed and turns as fast as a horse can, see
     * {@code CavalryCharge.turnRate}; whoever stops calling it gets the ordinary legs back.
     *
     * @param yaw  heading in degrees, as in {@code getYRot}
     * @param pace speed wanted, in blocks per tick
     */
    public void gallop(float yaw, double pace, long now) {
        if (level().isClientSide || isRearing(now)) {
            return;
        }
        reinYaw = yaw;
        reinPace = Mth.clamp(pace, 0.0, CavalryCharge.TOP_SPEED);
        reinedAt = now;
        if (!navigation.isDone()) {
            navigation.stop(); // one at a time
        }
    }

    /** Whether someone leads it with {@link #gallop} right now. */
    public boolean isLed() {
        return level().getGameTime() - reinedAt <= LEASE;
    }

    /** Stops dead and rears: a halberd, a wall. */
    public void rearUp(long now) {
        if (level().isClientSide || isRearing(now)) {
            return;
        }
        rearUntil = now + REAR_TICKS;
        reinedAt = Long.MIN_VALUE / 2;
        momentum = 0.0;
        navigation.stop();
        setGait(Gait.REAR);
        level().playSound(null, getX(), getY(), getZ(), ModSounds.LEGION_WARHORSE_REAR.get(), getSoundSource(), 1.0f, getVoicePitch());
    }

    /** On its hind legs. Known to the server only; everyone else sees the gait. */
    public boolean isRearing(long now) {
        return now < rearUntil;
    }

    /** How fast it really is, over the ground, in blocks per tick. */
    public double pace() {
        return pace;
    }

    /** Whether the ground some blocks ahead can be ridden on: no wall, no drop, no deep water. Budgeted; true if there was no budget to look. */
    public boolean isLaneOpen(double ahead) {
        return !(level() instanceof ServerLevel level) || ahead <= 0.0 || lane.isOpen(level, ahead, level.getGameTime());
    }

    @Override
    public void travel(Vec3 input) {
        if (level().isClientSide || !isEffectiveAi()) {
            super.travel(input);
            return;
        }
        if (isRearing(level().getGameTime())) {
            momentum = 0.0;
            setDeltaMovement(0.0, getDeltaMovement().y, 0.0);
            super.travel(Vec3.ZERO);
            return;
        }
        boolean led = isLed() && isAlive() && !isInLava() && !hasEffect(MobEffects.LEVITATION);
        if (led && getFluidHeight(FluidTags.WATER) < SWIMMING_DEPTH) {
            rideOn();
            return;
        }
        momentum = pace;
        if (led && reinPace > 0.0) {
            setYRot(Mth.approachDegrees(getYRot(), reinYaw, SteedMoveControl.TURN)); // swims where it is led
            super.travel(new Vec3(0.0, 0.0, 1.0));
        } else {
            super.travel(input);
        }
    }

    /**
     * Vanilla legs push against friction and end up at whatever speed comes out. A charge has to be as fast as the
     * lance reckons, so here the way is laid down and only walls and gravity take something off it.
     */
    private void rideOn() {
        double wanted = reinPace * getBlockSpeedFactor() * (isInWater() ? IN_SHALLOWS : 1.0);
        momentum = wanted > momentum ? Math.min(wanted, momentum + GATHER) : Math.max(wanted, momentum - BRAKE);
        float yaw = Mth.approachDegrees(getYRot(), reinYaw, (float) CavalryCharge.turnRate(pace));
        setYRot(yaw);
        yBodyRot = yaw;
        // The head knows the way before the body does
        float lead = Mth.clamp(Mth.degreesDifference(yaw, reinYaw), -HEAD_LEADS, HEAD_LEADS);
        yHeadRot = Mth.approachDegrees(yHeadRot, yaw + lead, HEAD_TURN + (float) CavalryCharge.turnRate(pace));

        double angle = Math.toRadians(yaw);
        double fromX = getX();
        double fromZ = getZ();
        setDeltaMovement(-Math.sin(angle) * momentum, getDeltaMovement().y, Math.cos(angle) * momentum);
        move(MoverType.SELF, getDeltaMovement());
        if (horizontalCollision) {
            momentum = Math.min(momentum, Math.hypot(getX() - fromX, getZ() - fromZ));
        }
        Vec3 after = getDeltaMovement();
        setDeltaMovement(after.x, (after.y - getGravity()) * 0.98, after.z);
        calculateEntityAnimation(false);
    }

    /** Turns on the spot, for one that stands guard. */
    void faceTowards(double x, double z) {
        float wanted = (float) (Mth.atan2(z - getZ(), x - getX()) * Mth.RAD_TO_DEG) - 90.0f;
        if (navigation.isDone()) {
            setYRot(Mth.approachDegrees(getYRot(), wanted, SteedMoveControl.TURN));
            yBodyRot = getYRot();
        }
    }

    // ---- Every tick -----------------------------------------------------------------------------------

    /** Whether it stands still in the middle of a stride, for a picture. See {@link Stillness}. */
    public boolean isHeldStill() {
        return entityData.get(HELD);
    }

    @Override
    public void tick() {
        if (level().isClientSide) {
            if (isHeldStill() && isAlive()) {
                Stillness.holdPose(this);
                return;
            }
        } else {
            boolean still = Stillness.holds(this);
            if (still != isHeldStill()) {
                entityData.set(HELD, still);
            }
            if (still) {
                return;
            }
        }
        super.tick();
        double moved = Math.hypot(getX() - xo, getZ() - zo);
        pace = moved > NO_STEP ? 0.0 : moved;
        if (!(level() instanceof ServerLevel level)) {
            if (gait() == Gait.GALLOP && onGround() && !isInWater()) {
                spawnSprintParticle();
            }
            return;
        }
        if (isRemoved()) {
            return;
        }
        long now = level.getGameTime();
        watchRider(now);
        if (isGuarding() && (now >= guardUntil || !isAlive())) {
            endGuard();
        }
        findGait(now);
        if (now >= nextWeatheringAt) {
            nextWeatheringAt = now + Weathering.INTERVAL;
            double way = Math.hypot(getX() - weatheredX, getZ() - weatheredZ);
            weatheredX = getX();
            weatheredZ = getZ();
            setMudLevel(Weathering.step(this, mud, way, isGuarding() || (rider != null && rider.getTarget() != null)));
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!settled) {
            settled = true;
            weatheredX = getX();
            weatheredZ = getZ();
            nextWeatheringAt = level().getGameTime() + Math.floorMod(getId(), (int) Weathering.INTERVAL);
            setNation(nation());
        }
        // Its own swimming goal rests while it is ridden
        if (isVehicle() && isInWater() && getFluidHeight(FluidTags.WATER) > getFluidJumpThreshold() && random.nextFloat() < 0.8f) {
            getJumpControl().jump();
        }
    }

    private void findGait(long now) {
        steadyPace += (pace - steadyPace) * GAIT_SETTLES;
        if (isRearing(now)) {
            setGait(Gait.REAR);
            return;
        }
        Gait gait = steadyPace > GALLOPS ? Gait.GALLOP : steadyPace > TROTS ? Gait.TROT : steadyPace > WALKS ? Gait.WALK : Gait.STAND;
        setGait(gait);
        if (onGround() && !isInWater()) {
            switch (gait) {
                case WALK -> beat(FOUR_BEATS, 1.8, 0.18f, 1.05f);
                case TROT -> beat(TWO_BEATS, 2.4, 0.35f, 1.0f);
                case GALLOP -> beat(THREE_BEATS, 3.6, 0.6f, 0.92f);
                default -> stride = 0.0;
            }
        }
    }

    /** Hooves come down by the ground covered, never by the clock: the drum quickens with the horse. */
    private void beat(double[] beats, double length, float volume, float pitch) {
        double from = stride;
        double to = from + pace / length;
        for (int i = 0; i < beats.length; i++) {
            boolean lands = (from < beats[i] && beats[i] <= to) || (from < beats[i] + 1.0 && beats[i] + 1.0 <= to);
            if (lands) {
                // The last hoof of the three carries the whole horse
                boolean heavy = beats.length == 3 && i == beats.length - 1;
                level().playSound(null, getX(), getY(), getZ(), ModSounds.LEGION_HOOF.get(), getSoundSource(),
                        heavy ? volume * 1.35f : volume, (heavy ? pitch * 0.88f : pitch) + (random.nextFloat() - 0.5f) * 0.08f);
            }
        }
        stride = to % 1.0;
    }

    // ---- The one who fell -----------------------------------------------------------------------------

    private void watchRider(long now) {
        if (getFirstPassenger() instanceof RetainerEntity up) {
            rider = up;
            riddenAt = now;
            if (isGuarding()) {
                endGuard(); // someone took the reins again
            }
        }
        if (rider == null) {
            return;
        }
        if (rider.isDeadOrDying()) {
            RetainerEntity fallen = rider;
            rider = null;
            standOver(fallen, now);
        } else if (now - riddenAt > JUST_PARTED || rider.isRemoved()) {
            rider = null;
        }
    }

    /** If the two meant much to each other, it stays with them and lets no enemy near. */
    private void standOver(RetainerEntity fallen, long now) {
        if (fallen.getVehicle() == this) {
            fallen.stopRiding();
        }
        UUID id = fallen.getUUID();
        float bond = getData(FluctlightAttachments.FLUCTLIGHT).getLambda(id.getMostSignificantBits(), id.getLeastSignificantBits());
        if (!isAlive() || bond < SoulSurge.DEEP_BOND || fallen.level() != level() || distanceToSqr(fallen) > STILL_THERE_SQ) {
            return;
        }
        guardPlace = fallen.position();
        guardUntil = now + GUARD_TICKS;
        slayer = fallen.getKillCredit();
        entityData.set(GUARDING, true);
        updateControlFlags(); // the saddle is empty: the legs are its own again, now and not in five ticks
        for (WrappedGoal goal : goalSelector.getAvailableGoals()) {
            if (goal.isRunning() && !(goal.getGoal() instanceof RiderlessVigil) && !(goal.getGoal() instanceof FloatGoal)) {
                goal.stop();
            }
        }
        Cortex.of(this).kindle(SoulSurge.Cause.HEROIC_STAND, fallen, now);
        rearUp(now);
    }

    private void endGuard() {
        guardUntil = 0L;
        slayer = null;
        entityData.set(GUARDING, false);
    }

    /** Whom it keeps away from the one on the ground: every enemy, and whoever did this, of whatever side. */
    boolean keepsOff(LivingEntity other) {
        return canAttack(other) && (other == slayer || RealmTreaties.isHostile(this, other));
    }

    /** Where its rider fell. */
    Vec3 guardPlace() {
        return guardPlace;
    }

    // ---- Riders ---------------------------------------------------------------------------------------

    /** Beside the horse and not on top of it: to the sword side first, then to the other. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        for (float side : new float[]{-90.0f, 90.0f, 180.0f}) {
            Vec3 aside = getCollisionHorizontalEscapeVector(getBbWidth(), passenger.getBbWidth(), getYRot() + side);
            Vec3 floor = floorBeside(getX() + aside.x, getZ() + aside.z, passenger);
            if (floor != null) {
                return floor;
            }
        }
        return position();
    }

    private Vec3 floorBeside(double x, double z, LivingEntity passenger) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(x, getY() - 1.0, z).mutable();
        double top = getBoundingBox().maxY;
        for (; pos.getY() <= top; pos.move(0, 1, 0)) {
            double height = level().getBlockFloorHeight(pos);
            if (!DismountHelper.isBlockFloorValid(height)) {
                continue;
            }
            Vec3 floor = new Vec3(x, pos.getY() + height, z);
            if (DismountHelper.canDismountTo(level(), passenger, passenger.getDimensions(passenger.getPose()).makeBoundingBox(floor))) {
                return floor;
            }
        }
        return null;
    }

    /** Nobody stays in the saddle of a horse that is falling. */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (dead && !level().isClientSide) {
            ejectPassengers();
        }
    }

    // ---- Friend and foe -------------------------------------------------------------------------------

    @Override
    public boolean canAttack(LivingEntity target) {
        if (target == this || !super.canAttack(target) || Comrades.onSameSide(nation(), target)) {
            return false;
        }
        RelationPolicy.Relation relation = RealmTreaties.relation(this, target);
        return relation != RelationPolicy.Relation.FRIEND && relation != RelationPolicy.Relation.PROTECTED;
    }

    @Override
    public boolean isAlliedTo(Entity other) {
        return Comrades.onSameSide(nation(), other) || super.isAlliedTo(other);
    }

    /** In the crowd a lance or a cleaver of its own side goes past it. */
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        Entity who = source.getEntity();
        if (Stillness.holds(this) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return true;
        }
        return (who instanceof RetainerEntity up && hasPassenger(up)) || (who != null && Comrades.onSameSide(nation(), who))
                || super.isInvulnerableTo(source);
    }

    @Override
    protected void doPush(Entity other) {
        if (level().isClientSide || !Comrades.makeRoom(this, nation(), other)) {
            super.doPush(other);
        }
    }

    /** As far as the forelegs reach when it rears. */
    @Override
    public boolean isWithinMeleeAttackRange(LivingEntity target) {
        double reach = FORELEGS + Math.max(0.0, (target.getBbWidth() - 0.6) * 0.5);
        double dx = target.getX() - getX();
        double dz = target.getZ() - getZ();
        return dx * dx + dz * dz <= reach * reach
                && target.getHitbox().maxY >= getY() - 0.6 && target.getHitbox().minY <= getY() + getBbHeight() + 1.0;
    }

    /** How hard the next one is hit that it runs into, before armor. 0 for its hooves as they are. */
    public void setImpact(float damage) {
        impact = Math.max(0.0f, damage);
    }

    /** Never called directly, see {@code FluctlightOverrideGoal.safeAttack}. */
    @Override
    public boolean doHurtTarget(Entity target) {
        if (target instanceof LivingEntity living && !canAttack(living)) {
            return false;
        }
        return impact > 0.0f ? target.hurt(damageSources().mobAttack(this), impact) : super.doHurtTarget(target);
    }

    // ---- Saving ---------------------------------------------------------------------------------------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString(TAG_NATION, nation().key());
        tag.putFloat(TAG_MUD, mud);
        if (isGuarding()) {
            tag.putLong(TAG_GUARD_UNTIL, guardUntil);
            tag.putDouble(TAG_GUARD_X, guardPlace.x);
            tag.putDouble(TAG_GUARD_Y, guardPlace.y);
            tag.putDouble(TAG_GUARD_Z, guardPlace.z);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains(TAG_NATION, Tag.TAG_STRING)) {
            entityData.set(NATION, NationId.fromKey(tag.getString(TAG_NATION)).id());
        }
        setMudLevel(tag.getFloat(TAG_MUD));
        guardUntil = tag.getLong(TAG_GUARD_UNTIL);
        guardPlace = new Vec3(tag.getDouble(TAG_GUARD_X), tag.getDouble(TAG_GUARD_Y), tag.getDouble(TAG_GUARD_Z));
        entityData.set(GUARDING, guardUntil > 0L);
    }

    /** Into another world: the place it guarded is not there. */
    @Override
    public void restoreFrom(Entity former) {
        super.restoreFrom(former);
        endGuard();
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    // ---- Seen and heard -------------------------------------------------------------------------------

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        double far = SEEN_FROM * Math.min(1.0, getViewScale());
        return distance < far * far;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.LEGION_WARHORSE_SNORT.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 600;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.HORSE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.HORSE_DEATH;
    }

    /** The hooves have a rhythm of their own, see {@link #beat}. */
    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
    }
}
