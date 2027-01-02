package com.fluctlight.mc.gametest;

import com.fluctlight.mc.ai.body.BodyController;
import com.fluctlight.mc.ai.body.CombatActuator;
import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.server.FluctlightServerHandler;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * One GameTest's stage: a walled stone floor of 21 x 21 at night, empty except for what the test puts there, and
 * a creative onlooker in the corner (Fluctlight only thinks near players). The floor is at y = 1; mobs stand at 2.
 */
final class Arena {
    static final String TEMPLATE = "gametest_arena";
    static final int GROUND = 2;

    final GameTestHelper test;
    final ServerLevel level;
    /** Must equal the timeoutTicks of the test; one tick earlier the failure tells what was missing. */
    long timeout = 400L;
    private boolean finished;

    Arena(GameTestHelper test) {
        this.test = test;
        this.level = test.getLevel();
        test.setNight();
        // Tests run one after another, but a failed one leaves its cast behind
        for (ServerPlayer p : List.copyOf(level.players())) {
            level.removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
        List<Entity> leftovers = new ArrayList<>();
        level.getAllEntities().forEach(leftovers::add);
        leftovers.forEach(Entity::discard);
        addOnlooker();
    }

    /** Somebody has to be there, or nothing thinks. */
    void addOnlooker() {
        Vec3 corner = at(1.5, 6, 1.5);
        visit(level, corner.x, corner.y, corner.z);
    }

    /** Anywhere, in any level. */
    static ServerPlayer visit(ServerLevel level, double x, double y, double z) {
        ServerPlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "onlooker"));
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), connection, player,
                CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override
            public void tick() {
            }

            @Override
            public void send(Packet<?> packet, PacketSendListener listener) {
            }
        };
        player.setGameMode(GameType.CREATIVE);
        player.moveTo(x, y, z);
        level.addNewPlayer(player);
        return player;
    }

    Vec3 at(double x, double y, double z) {
        return test.absoluteVec(new Vec3(x, y, z));
    }

    /** With a fixed, unremarkable character: spawn temperaments are random. */
    <E extends Mob> E mob(EntityType<E> type, double x, double z) {
        E mob = test.spawn(type, new Vec3(x, GROUND, z));
        FluctlightState s = heart(mob);
        s.initTemperament(0.7f, 0.4f, 0.2f, 0.5f);
        s.c = 0.0f;
        s.cPrev = 0.0f;
        return mob;
    }

    /** Someone who only stands there and can take a lot. */
    <E extends Mob> E dummy(EntityType<E> type, double x, double z) {
        E mob = mob(type, x, z);
        mob.setNoAi(true);
        if (mob.getAttribute(Attributes.MAX_HEALTH) != null) {
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
            mob.setHealth(200.0f);
        }
        return mob;
    }

    static FluctlightState heart(Mob mob) {
        return mob.getData(FluctlightAttachments.FLUCTLIGHT);
    }

    static float lambda(Mob self, LivingEntity other) {
        return heart(self).getLambda(other.getUUID().getMostSignificantBits(), other.getUUID().getLeastSignificantBits());
    }

    /** What the lambda injector does. */
    static void inject(Mob self, LivingEntity other, float lambda) {
        UUID id = other.getUUID();
        heart(self).forceSetLambda(id.getMostSignificantBits(), id.getLeastSignificantBits(),
                FluctlightServerHandler.baselineLambda(self, other), lambda);
    }

    static boolean wants(Mob mob, IntentCommand command, LivingEntity about) {
        FluctlightState s = heart(mob);
        return s.command() == command && s.targetUuidMost == about.getUUID().getMostSignificantBits()
                && s.targetUuidLeast == about.getUUID().getLeastSignificantBits();
    }

    static CombatActuator combat(Mob mob) {
        return BodyController.of(mob).combat();
    }

    static boolean isHurt(LivingEntity e) {
        return e.getHealth() < e.getMaxHealth();
    }

    static void strike(LivingEntity victim, Mob attacker, float damage) {
        victim.hurt(attacker.damageSources().mobAttack(attacker), damage);
    }

    List<Projectile> shotsOf(Entity shooter) {
        return level.getEntitiesOfClass(Projectile.class, test.getBounds().inflate(4.0), p -> p.getOwner() == shooter);
    }

    /** Until the test is done: afterwards the stage is empty, and there is nothing left to check. */
    void eachTick(Runnable check) {
        test.onEachTick(() -> {
            if (!finished) {
                check.run();
            }
        });
    }

    /** Ends the test and clears the stage for the next one. */
    void done() {
        finished = true;
        test.succeed();
        test.killAllEntities();
        for (ServerPlayer p : List.copyOf(level.players())) {
            level.removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
    }

    /** Succeeds as soon as the condition holds; the test framework fails it at the timeout. */
    void doneWhen(BooleanSupplier condition, Supplier<String> state) {
        eachTick(() -> {
            if (condition.getAsBoolean()) {
                done();
            }
        });
        test.runAtTickTime(timeout - 1L, () -> test.fail("still waiting: " + state.get()));
    }
}
