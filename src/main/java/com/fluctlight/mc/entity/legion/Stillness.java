package com.fluctlight.mc.entity.legion;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.HashSet;
import java.util.Set;

/**
 * A battle that holds its breath, for those who take pictures of it. Soldiers, their horses, their bolts and their
 * banners stay in the pose of that very tick; the world around them, the wind in their cloaks and whoever looks at
 * them go on. Each of them asks here, so that those who come later stand still as well. Nothing of it is saved.
 */
public final class Stillness {
    private static final Set<ResourceKey<Level>> STILL = new HashSet<>();

    private Stillness() {
    }

    /** @return false if it was still already */
    public static boolean begin(ServerLevel level) {
        return STILL.add(level.dimension());
    }

    /** @return false if nobody was holding still */
    public static boolean end(ServerLevel level) {
        return STILL.remove(level.dimension());
    }

    public static boolean isOver(Level level) {
        return STILL.isEmpty() || !STILL.contains(level.dimension());
    }

    public static void clearLevel(ResourceKey<Level> dimension) {
        STILL.remove(dimension);
    }

    public static void clearAll() {
        STILL.clear();
    }

    /** Whether this one takes no part in time right now. The dying finish what they have begun. */
    public static boolean holds(Entity e) {
        return !STILL.isEmpty() && !e.level().isClientSide && isPartOfIt(e) && STILL.contains(e.level().dimension())
                && (!(e instanceof LivingEntity living) || living.isAlive());
    }

    public static boolean isPartOfIt(Entity e) {
        return e instanceof RetainerEntity || e instanceof WarhorseEntity || e instanceof RealmBolt || e instanceof BattleBannerEntity;
    }

    /** On a client: nothing is left to blend between this tick and the last. */
    static void holdPose(LivingEntity e) {
        e.yBodyRotO = e.yBodyRot;
        e.yHeadRotO = e.yHeadRot;
        e.yRotO = e.getYRot();
        e.xRotO = e.getXRot();
        e.oAttackAnim = e.attackAnim;
        e.hurtTime = 0; // nobody wants the red of a wound in every picture
    }
}
