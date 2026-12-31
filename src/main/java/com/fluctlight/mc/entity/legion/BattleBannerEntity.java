package com.fluctlight.mc.entity.legion;

import com.fluctlight.mc.core.legion.BannerDuty;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.item.legion.GreatBannerItem;
import com.fluctlight.mc.registry.ModEntities;
import com.fluctlight.mc.registry.ModSounds;
import com.fluctlight.mc.society.WarBanners;
import com.fluctlight.mc.world.BannerLedger;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * A great banner that nobody holds: it stands where somebody has planted it, falls, or lies in the mud. A banner is
 * either this or in the hands of a soldier, never both, and {@link BannerLedger} knows which.
 */
public class BattleBannerEntity extends Entity {
    private static final EntityDataAccessor<Byte> NATION = SynchedEntityData.defineId(BattleBannerEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> PLANTED = SynchedEntityData.defineId(BattleBannerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Long> FELL_AT = SynchedEntityData.defineId(BattleBannerEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> HELD_AT = SynchedEntityData.defineId(BattleBannerEntity.class, EntityDataSerializers.LONG);

    private static final double GRAVITY = 0.06;
    private static final double SEEN_FROM = 160.0;
    private static final String TAG_BANNER = "Banner";
    private static final String TAG_COUNT = "Count";
    private static final String TAG_NATION = "Nation";
    private static final String TAG_PLANTED = "Planted";
    private static final String TAG_FELL_AT = "FellAt";
    private static final String TAG_SQUAD = "Squad";

    private UUID banner;
    private int count;
    /** The squad it belonged to, or null. */
    private UUID squad;
    private UUID lastBearer;
    private boolean landed;

    public BattleBannerEntity(EntityType<? extends BattleBannerEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(NATION, NationId.NONE.id());
        builder.define(PLANTED, false);
        builder.define(FELL_AT, 0L);
        builder.define(HELD_AT, 0L);
    }

    // ---- Out of someone's hands -----------------------------------------------------------------------

    /**
     * It slips from the hands of this soldier and begins to fall. Only {@link RetainerEntity#dropBanner} calls this.
     *
     * @param yaw to which side it falls
     * @return null if it was not theirs in the first place
     */
    static BattleBannerEntity slip(ServerLevel level, RetainerEntity from, UUID banner, NationId nation, UUID squad, float yaw) {
        BattleBannerEntity fallen = ModEntities.BATTLE_BANNER.get().create(level);
        if (fallen == null) {
            return null;
        }
        int count = BannerLedger.of(level).pass(banner, from.getUUID(), fallen.getUUID());
        if (count < 0) {
            return null;
        }
        fallen.take(banner, count, nation);
        fallen.squad = squad;
        fallen.lastBearer = from.getUUID();
        fallen.moveTo(from.getX(), from.getY(), from.getZ(), yaw, 0.0f);
        fallen.setDeltaMovement(from.getRootVehicle().getDeltaMovement().multiply(0.4, 0.0, 0.4));
        fallen.entityData.set(FELL_AT, level.getGameTime());
        level.addFreshEntity(fallen);
        fallen.playSound(ModSounds.LEGION_BANNER_SLIP.get(), 2.0f, 1.0f);
        return fallen;
    }

    /** A new one, planted by someone who had it as a thing. */
    public static BattleBannerEntity plant(ServerLevel level, Vec3 at, float yaw, NationId nation) {
        BattleBannerEntity planted = ModEntities.BATTLE_BANNER.get().create(level);
        if (planted == null) {
            return null;
        }
        UUID banner = UUID.randomUUID();
        planted.take(banner, BannerLedger.of(level).found(banner, planted.getUUID()), nation);
        planted.moveTo(at.x, at.y, at.z, yaw, 0.0f);
        planted.entityData.set(PLANTED, true);
        level.addFreshEntity(planted);
        return planted;
    }

    private void take(UUID id, int times, NationId nation) {
        banner = id;
        count = times;
        entityData.set(NATION, nation.id());
    }

    /** Someone takes it up. Whoever comes second finds nothing there. @return whether it is theirs now */
    public boolean giveTo(RetainerEntity soldier, long now) {
        if (isRemoved() || banner == null || !(level() instanceof ServerLevel level) || soldier.carriesBanner() || !soldier.isAlive()) {
            return false;
        }
        int next = BannerLedger.of(level).pass(banner, getUUID(), soldier.getUUID());
        if (next < 0) {
            return false;
        }
        soldier.receiveBanner(banner, next, nation(), now);
        discard();
        return true;
    }

    /** One that stands is pushed over. */
    public void topple(float yaw) {
        if (isPlanted()) {
            setYRot(yaw);
            landed = false;
            entityData.set(FELL_AT, level().getGameTime());
            entityData.set(PLANTED, false);
            playSound(ModSounds.LEGION_BANNER_SLIP.get(), 2.0f, 1.0f);
        }
    }

    // ---- What others can see --------------------------------------------------------------------------

    public NationId nation() {
        return NationId.fromId(entityData.get(NATION));
    }

    public UUID bannerId() {
        return banner;
    }

    public UUID squad() {
        return squad;
    }

    public UUID lastBearer() {
        return lastBearer;
    }

    /** It stands on its own. */
    public boolean isPlanted() {
        return entityData.get(PLANTED);
    }

    /** Ticks since it began to fall. */
    public long fallAge(long now) {
        long held = entityData.get(HELD_AT);
        return (held != 0L ? held : now) - entityData.get(FELL_AT);
    }

    /** Whether it lies and somebody could pick it up. */
    public boolean isDown(long now) {
        return !isPlanted() && BannerDuty.isDown(fallAge(now)) && onGround();
    }

    /** Degrees from upright, for those who draw it. */
    public float tilt(long now, float partial) {
        return isPlanted() ? 0.0f : (float) BannerDuty.tilt(fallAge(now) + (entityData.get(HELD_AT) != 0L ? 0.0f : partial));
    }

    // ---- Every tick -----------------------------------------------------------------------------------

    @Override
    public void tick() {
        if (level() instanceof ServerLevel level) {
            if (banner == null) {
                discard(); // summoned by nobody: no name, no banner
                return;
            }
            if (Stillness.holds(this)) {
                if (entityData.get(HELD_AT) == 0L) {
                    entityData.set(HELD_AT, level.getGameTime());
                }
                WarBanners.report(this);
                return;
            }
            long held = entityData.get(HELD_AT);
            if (held != 0L) {
                entityData.set(FELL_AT, entityData.get(FELL_AT) + level.getGameTime() - held);
                entityData.set(HELD_AT, 0L);
            }
        } else if (entityData.get(HELD_AT) != 0L) {
            return;
        }
        super.tick();
        Vec3 motion = getDeltaMovement().add(0.0, isInWater() ? -GRAVITY * 0.3 : -GRAVITY, 0.0);
        setDeltaMovement(motion);
        move(MoverType.SELF, motion);
        double drag = onGround() ? 0.5 : 0.92;
        setDeltaMovement(getDeltaMovement().multiply(drag, 0.98, drag));
        if (level() instanceof ServerLevel level) {
            WarBanners.report(this);
            if (!landed && isDown(level.getGameTime())) {
                landed = true;
                land(level);
            }
        }
    }

    /** The whole length of it hits the ground. */
    private void land(ServerLevel level) {
        if (fallAge(level.getGameTime()) > BannerDuty.FALL_TICKS + 60L) {
            return; // has been lying here since before the world was opened
        }
        playSound(ModSounds.LEGION_BANNER_FALL.get(), 2.0f, 1.0f);
        BlockState ground = level.getBlockState(getBlockPosBelowThatAffectsMyMovement());
        if (!ground.isAir()) {
            Vec3 along = Vec3.directionFromRotation(0.0f, getYRot());
            for (int i = 1; i <= 4; i++) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX() + along.x * i, getY() + 0.1,
                        getZ() + along.z * i, 6, 0.3, 0.05, 0.3, 0.05);
            }
        }
    }

    // ---- Hands and blows ------------------------------------------------------------------------------

    /** A player with an empty hand takes it along. From then on it is a thing, until somebody plants it again. */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (!player.getItemInHand(hand).isEmpty() || !isPlanted() && !isDown(level().getGameTime())) {
            return InteractionResult.PASS;
        }
        if (level() instanceof ServerLevel && !isRemoved()) {
            ItemStack stack = GreatBannerItem.of(nation());
            discard();
            player.setItemInHand(hand, stack);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved()) {
            return false;
        }
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.isCreativePlayer()) {
            discard();
            return true;
        }
        if (isPlanted() && source.getSourcePosition() != null) {
            Vec3 away = position().subtract(source.getSourcePosition());
            topple((float) Math.toDegrees(Math.atan2(away.z, away.x)) - 90.0f);
            return true;
        }
        return false;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    public SoundSource getSoundSource() {
        return SoundSource.NEUTRAL;
    }

    @Override
    protected MovementEmission getMovementEmission() {
        return MovementEmission.NONE;
    }

    // ---- In and out of the world ----------------------------------------------------------------------

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        if (level() instanceof ServerLevel level && banner != null && !BannerLedger.of(level).admit(banner, getUUID(), count)) {
            banner = null; // somebody has picked it up since this was written down
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && banner != null && level() instanceof ServerLevel level) {
            BannerLedger.of(level).retire(banner, getUUID()); // does nothing if it was handed on
        }
        super.remove(reason);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (banner != null) {
            tag.putUUID(TAG_BANNER, banner);
        }
        tag.putInt(TAG_COUNT, count);
        tag.putString(TAG_NATION, nation().key());
        tag.putBoolean(TAG_PLANTED, isPlanted());
        tag.putLong(TAG_FELL_AT, entityData.get(FELL_AT));
        if (squad != null) {
            tag.putUUID(TAG_SQUAD, squad);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        banner = tag.hasUUID(TAG_BANNER) ? tag.getUUID(TAG_BANNER) : null;
        count = tag.getInt(TAG_COUNT);
        entityData.set(NATION, NationId.fromKey(tag.contains(TAG_NATION, Tag.TAG_STRING) ? tag.getString(TAG_NATION) : "").id());
        entityData.set(PLANTED, tag.getBoolean(TAG_PLANTED));
        entityData.set(FELL_AT, tag.getLong(TAG_FELL_AT));
        squad = tag.hasUUID(TAG_SQUAD) ? tag.getUUID(TAG_SQUAD) : null;
    }

    // ---- Seen from afar -------------------------------------------------------------------------------

    /** The pole and the cloth reach far beyond the thing that lies there. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(BannerDuty.HEIGHT + 0.5);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        double far = SEEN_FROM * Math.min(1.0, getViewScale());
        return distance < far * far;
    }
}
