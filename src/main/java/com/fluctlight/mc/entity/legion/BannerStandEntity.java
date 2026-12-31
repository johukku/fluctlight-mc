package com.fluctlight.mc.entity.legion;

import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.realm.BannerStage;
import com.fluctlight.mc.core.realm.SettlementMind;
import com.fluctlight.mc.realm.RealmText;
import com.fluctlight.mc.realm.SettlementSavedData;
import com.fluctlight.mc.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;

import java.util.UUID;
import java.util.function.ToIntFunction;

/**
 * The mast of a village. It is no block, and nothing had to give way for it. Which village it belongs to and how many
 * masts there were before it stands in {@link SettlementSavedData}; one that the book does not know goes away by itself,
 * so that no village ever has two. How high the banner hangs is all it has to say.
 */
public class BannerStandEntity extends Entity {
    private static final EntityDataAccessor<Byte> STAGE = SynchedEntityData.defineId(BannerStandEntity.class, EntityDataSerializers.BYTE);
    /** Whose banner the village flies of its own will. */
    private static final EntityDataAccessor<Byte> NATION = SynchedEntityData.defineId(BannerStandEntity.class, EntityDataSerializers.BYTE);
    /** Whose soldiers have the say. If it is somebody else, two banners hang there, and one of them is torn. */
    private static final EntityDataAccessor<Byte> CONTROLLER = SynchedEntityData.defineId(BannerStandEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> YARN = SynchedEntityData.defineId(BannerStandEntity.class, EntityDataSerializers.INT);

    public static final double HEIGHT = 6.4;
    private static final double SEEN_FROM = 192.0;
    /** Share of the mast that a banner climbs or comes down in one tick: half a minute for all of it would be too long. */
    private static final float HOIST = 0.008f;
    private static final float LEAN = 0.02f;

    private static final String TAG_SETTLEMENT = "Settlement";
    private static final String TAG_COUNT = "Count";
    private static final String TAG_STAGE = "Stage";
    private static final String TAG_NATION = "Nation";
    private static final String TAG_CONTROLLER = "Controller";

    private long settlement;
    private int count;

    // What the client shows: it takes a banner a while to get where it should be
    private boolean shown;
    private float height;
    private float heightBefore;
    private float lean;
    private float leanBefore;
    private NationId cloth = NationId.NONE;

    public BannerStandEntity(EntityType<? extends BannerStandEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STAGE, BannerStage.RELEASE.id());
        builder.define(NATION, NationId.NONE.id());
        builder.define(CONTROLLER, NationId.NONE.id());
        builder.define(YARN, 0xFFFFFF);
    }

    /**
     * Puts up the mast of a village.
     *
     * @param book writes down that this is the one from now on, and says which one of all it is
     */
    public static BannerStandEntity raise(ServerLevel level, SettlementMind mind, BlockPos at, ToIntFunction<UUID> book) {
        BannerStandEntity stand = ModEntities.BANNER_STAND.get().create(level);
        if (stand == null) {
            return null;
        }
        stand.settlement = mind.id();
        stand.count = book.applyAsInt(stand.getUUID());
        stand.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, Math.floorMod(mind.id(), 4L) * 90.0f, 0.0f);
        stand.show(mind);
        level.addFreshEntity(stand);
        return stand;
    }

    /** Everyone can see from afar how it stands with the village. */
    public void show(SettlementMind mind) {
        byte stage = mind.stage().id();
        if (entityData.get(STAGE) != stage && tickCount > 0) {
            playSound(SoundEvents.LEASH_KNOT_PLACE, 1.6f, 0.7f);
        }
        entityData.set(STAGE, stage);
        entityData.set(NATION, mind.sovereign().id());
        entityData.set(CONTROLLER, mind.controller().id());
        entityData.set(YARN, mind.stitchColor());
    }

    // ---- What others can see --------------------------------------------------------------------------

    public long settlement() {
        return settlement;
    }

    public int count() {
        return count;
    }

    public BannerStage stage() {
        return BannerStage.fromId(entityData.get(STAGE));
    }

    public NationId nation() {
        return NationId.fromId(entityData.get(NATION));
    }

    public NationId controller() {
        return NationId.fromId(entityData.get(CONTROLLER));
    }

    public boolean isOccupied() {
        return controller() != NationId.NONE && controller() != nation();
    }

    /** The color of the village itself, on the pennant that never comes down. */
    public int yarn() {
        return entityData.get(YARN);
    }

    public float height(float partial) {
        return shown ? Mth.lerp(partial, heightBefore, height) : stage().height();
    }

    public float lean(float partial) {
        return shown ? Mth.lerp(partial, leanBefore, lean) : stage().lean();
    }

    /** Whose cloth is on the rope: the old one until it is down. */
    public NationId cloth() {
        return shown ? cloth : nation();
    }

    // ---- Every tick -----------------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            hoist();
        } else if (settlement == 0L) {
            discard(); // summoned by nobody: no village, no mast
        }
    }

    private void hoist() {
        float to = cloth == nation() ? stage().height() : 0.0f;
        if (!shown) {
            shown = true;
            cloth = nation();
            height = heightBefore = stage().height();
            lean = leanBefore = stage().lean();
            return;
        }
        heightBefore = height;
        leanBefore = lean;
        height += Mth.clamp(to - height, -HOIST, HOIST);
        lean += Mth.clamp(stage().lean() - lean, -LEAN, LEAN);
        if (height <= 0.0f) {
            cloth = nation();
        }
    }

    // ---- Hands and blows ------------------------------------------------------------------------------

    /** Whoever asks is told the name of the place and what everybody can see. */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !player.getItemInHand(hand).isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level().isClientSide) {
            String state = isOccupied() ? "occupied" : nation() == NationId.NONE ? "free" : stage().key();
            player.displayClientMessage(Component.translatable("message.flickermark.banner_stand." + state, RealmText.village(settlement),
                    RealmText.nation(isOccupied() ? controller() : nation())), true);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    /** It belongs to the village, and nobody else takes it down. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && !isRemoved() && source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            discard();
            return true;
        }
        return false;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    /** What is shot across the village goes past it. */
    @Override
    public boolean canBeHitByProjectile() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE;
    }

    @Override
    public boolean canChangeDimensions(Level from, Level to) {
        return false;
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
        if (level() instanceof ServerLevel level && !SettlementSavedData.of(level).admits(settlement, getUUID(), count)) {
            settlement = 0L; // there has been another one since this was written down
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putLong(TAG_SETTLEMENT, settlement);
        tag.putInt(TAG_COUNT, count);
        tag.putByte(TAG_STAGE, stage().id());
        tag.putString(TAG_NATION, nation().key());
        tag.putString(TAG_CONTROLLER, controller().key());
        tag.putInt("Yarn", yarn());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        settlement = tag.getLong(TAG_SETTLEMENT);
        count = tag.getInt(TAG_COUNT);
        entityData.set(STAGE, BannerStage.fromId(tag.getByte(TAG_STAGE)).id());
        entityData.set(NATION, NationId.fromKey(tag.getString(TAG_NATION)).id());
        entityData.set(CONTROLLER, NationId.fromKey(tag.getString(TAG_CONTROLLER)).id());
        entityData.set(YARN, tag.getInt("Yarn"));
    }

    // ---- Seen from afar -------------------------------------------------------------------------------

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(2.0, 0.0, 2.0).expandTowards(0.0, HEIGHT, 0.0);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        double far = SEEN_FROM * Math.min(1.0, getViewScale());
        return distance < far * far;
    }
}
