package com.fluctlight.mc.command;

import com.fluctlight.mc.FluctlightConfig;
import com.fluctlight.mc.core.legion.BattlePlan;
import com.fluctlight.mc.core.legion.Deed;
import com.fluctlight.mc.core.legion.DeedLog;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.entity.legion.BattleBannerEntity;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.entity.legion.Stillness;
import com.fluctlight.mc.society.BattleMuster;
import com.fluctlight.mc.society.LegionConduct;
import com.fluctlight.mc.society.WarBanners;
import com.fluctlight.mc.world.valley.TwinGateValley;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * {@code /fmark}: for those who direct a battle, and for anyone who wants to know why a soldier did what it did.
 * It draws up lines, holds them still for a picture and lets a banner fall. It gives no orders: once they stand there,
 * what happens is up to the soldiers.
 */
public final class FmarkCommand {
    private static final String KEY = "commands.flickermark.fmark.";
    private static final int DIRECTOR = 2;
    private static final double CLEARS = 96.0;
    private static final double BANNER_WITHIN = 64.0;
    /** A refusal is what people ask about: for so long it is told before a charge that came after it. */
    private static final long REFUSAL_FIRST = 200L;

    private static final SimpleCommandExceptionType NO_BANNER = error("banner.none");
    private static final SimpleCommandExceptionType STILL_ALREADY = error("freeze.already");
    private static final SimpleCommandExceptionType NOT_STILL = error("unfreeze.not_frozen");
    private static final SimpleCommandExceptionType NO_ROOM = error("battle.no_room");
    private static final SimpleCommandExceptionType NO_SOLDIER = error("trace.no_soldier");

    private FmarkCommand() {
    }

    private static SimpleCommandExceptionType error(String key) {
        return new SimpleCommandExceptionType(Component.translatable(KEY + key));
    }

    /** On the game event bus. */
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("fmark")
                .then(Commands.literal("battle").requires(FmarkCommand::isDirector)
                        .then(start())
                        .then(Commands.literal("freeze").executes(c -> freeze(c.getSource())))
                        .then(Commands.literal("unfreeze").executes(c -> unfreeze(c.getSource())))
                        .then(Commands.literal("clear").executes(c -> clear(c.getSource()))))
                .then(Commands.literal("banner").requires(FmarkCommand::isDirector)
                        .then(Commands.literal("fall").executes(c -> letBannerFall(c.getSource()))))
                .then(Commands.literal("trace")
                        .then(Commands.argument("target", EntityArgument.entity())
                                .executes(c -> trace(c.getSource(), EntityArgument.getEntity(c, "target"))))));
    }

    private static boolean isDirector(CommandSourceStack source) {
        return source.hasPermission(DIRECTOR);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> start() {
        return Commands.literal("start")
                .then(Commands.literal(NationId.CANDELIS.key())
                        .then(Commands.argument("white", IntegerArgumentType.integer(1))
                                .then(Commands.literal("vs")
                                        .then(Commands.literal(NationId.ORDVARG.key())
                                                .then(orInValley(Commands.argument("black", IntegerArgumentType.integer(1)), false)
                                                        .then(Commands.literal("at")
                                                                .then(orInValley(Commands.argument("pos", BlockPosArgument.blockPos()), true))))))));
    }

    private static <T extends ArgumentBuilder<CommandSourceStack, T>> T orInValley(T node, boolean placed) {
        return node.executes(c -> start(c, placed, false))
                .then(Commands.literal("valley").executes(c -> start(c, placed, true)));
    }

    // ---- Battle ---------------------------------------------------------------------------------------

    /** @return how many soldiers stand there now */
    private static int start(CommandContext<CommandSourceStack> c, boolean placed, boolean valley) throws CommandSyntaxException {
        CommandSourceStack source = c.getSource();
        ServerLevel level = source.getLevel();
        BlockPos at = placed ? BlockPosArgument.getLoadedBlockPos(c, "pos") : BlockPos.containing(source.getPosition());
        int askedWhite = IntegerArgumentType.getInteger(c, "white");
        int askedBlack = IntegerArgumentType.getInteger(c, "black");
        int most = most();
        int white = Math.min(askedWhite, most);
        int black = Math.min(askedBlack, most);
        Vec3 left;
        Vec3 right;
        if (valley) {
            TwinGateValley.Site site = TwinGateValley.place(level, at);
            left = site.whiteLine();
            right = site.blackLine();
            liftOut(source.getEntity(), level);
        } else {
            Vec3 middle = Vec3.atBottomCenterOf(at);
            left = middle.add(-BattlePlan.APART / 2.0, 0.0, 0.0);
            right = middle.add(BattlePlan.APART / 2.0, 0.0, 0.0);
        }
        BattleMuster.Side candelis = BattleMuster.draw(level, NationId.CANDELIS, white, left, right, BattlePlan.ABREAST);
        BattleMuster.Side ordvarg = BattleMuster.draw(level, NationId.ORDVARG, black, right, left, BattlePlan.ABREAST);
        int standing = candelis.soldiers().size() + ordvarg.soldiers().size();
        if (standing == 0) {
            throw NO_ROOM.create();
        }
        BattleMuster.meet(candelis, ordvarg);
        source.sendSuccess(() -> Component.translatable(KEY + "battle.start", candelis.soldiers().size(), ordvarg.soldiers().size()), true);
        if (white < askedWhite || black < askedBlack) {
            source.sendSuccess(() -> Component.translatable(KEY + "battle.capped", most), false);
        }
        int missing = candelis.withoutPlace() + ordvarg.withoutPlace();
        if (missing > 0) {
            source.sendSuccess(() -> Component.translatable(KEY + "battle.without_place", missing), false);
        }
        return standing;
    }

    /** Whoever stood where a pier or a bank is now, stands on top of it. */
    private static void liftOut(Entity who, ServerLevel level) {
        if (who != null && who.level() == level && !who.isSpectator() && !level.noCollision(who)) {
            who.teleportTo(who.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING, who.getBlockX(), who.getBlockZ()), who.getZ());
        }
    }

    /** Per side, by what the server is set up to bear. */
    private static int most() {
        return switch (FluctlightConfig.performanceTier()) {
            case STANDARD -> BattlePlan.MOST_STANDARD;
            case HIGH -> BattlePlan.MOST_HIGH;
            case UNLEASHED -> BattlePlan.MOST_UNLEASHED;
        };
    }

    /** @return how many stand still now, horses, bolts and banners included */
    private static int freeze(CommandSourceStack source) throws CommandSyntaxException {
        if (!Stillness.begin(source.getLevel())) {
            throw STILL_ALREADY.create();
        }
        int n = countCast(source.getLevel());
        source.sendSuccess(() -> Component.translatable(KEY + "freeze", n), true);
        return n;
    }

    private static int unfreeze(CommandSourceStack source) throws CommandSyntaxException {
        if (!Stillness.end(source.getLevel())) {
            throw NOT_STILL.create();
        }
        int n = countCast(source.getLevel());
        source.sendSuccess(() -> Component.translatable(KEY + "unfreeze", n), true);
        return n;
    }

    private static int countCast(ServerLevel level) {
        int n = 0;
        for (Entity e : level.getAllEntities()) {
            if (Stillness.isPartOfIt(e) && e.isAlive()) {
                n++;
            }
        }
        return n;
    }

    /** @return how many were taken away */
    private static int clear(CommandSourceStack source) {
        List<Entity> cast = source.getLevel().getEntities((Entity) null, AABB.ofSize(source.getPosition(), 2.0 * CLEARS, 2.0 * CLEARS, 2.0 * CLEARS),
                e -> Stillness.isPartOfIt(e) && e.distanceToSqr(source.getPosition()) <= CLEARS * CLEARS);
        cast.forEach(Entity::discard);
        source.sendSuccess(() -> Component.translatable(KEY + "clear", cast.size()), true);
        return cast.size();
    }

    // ---- Banner ---------------------------------------------------------------------------------------

    private static int letBannerFall(CommandSourceStack source) throws CommandSyntaxException {
        ServerLevel level = source.getLevel();
        Vec3 at = source.getPosition();
        RetainerEntity bearer = WarBanners.bearerNear(level, at.x, at.y, at.z, BANNER_WITHIN);
        if (bearer != null && bearer.dropBanner(bearer.getYRot()) != null) {
            source.sendSuccess(() -> Component.translatable(KEY + "banner.dropped", bearer.getDisplayName()), true);
            return 1;
        }
        BattleBannerEntity planted = level.getEntitiesOfClass(BattleBannerEntity.class,
                        AABB.ofSize(at, 2.0 * BANNER_WITHIN, 2.0 * BANNER_WITHIN, 2.0 * BANNER_WITHIN), BattleBannerEntity::isPlanted)
                .stream().min(Comparator.comparingDouble(b -> b.distanceToSqr(at))).orElseThrow(NO_BANNER::create);
        planted.topple(planted.getYRot());
        source.sendSuccess(() -> Component.translatable(KEY + "banner.toppled"), true);
        return 1;
    }

    // ---- Trace ----------------------------------------------------------------------------------------

    /** One line, in words. How an order weighed in numbers is for those who direct. */
    private static int trace(CommandSourceStack source, Entity target) throws CommandSyntaxException {
        LegionConduct conduct = target instanceof Mob mob && !mob.level().isClientSide ? LegionConduct.of(mob) : null;
        if (conduct == null) {
            throw NO_SOLDIER.create();
        }
        long now = target.level().getGameTime();
        DeedLog.Entry deed = worthTelling(conduct.deeds(), now);
        if (deed == null) {
            source.sendSuccess(() -> Component.translatable(KEY + "trace.nothing", target.getDisplayName()), false);
            return 1;
        }
        MutableComponent line = deed.deed() == Deed.REFUSED
                ? Component.translatable(KEY + "trace." + deed.deed().key(), target.getDisplayName(), deed.about())
                : Component.translatable(KEY + "trace." + deed.deed().key(), target.getDisplayName());
        line.append(Component.translatable(KEY + "trace.ago", (now - deed.at()) / 20L));
        if (isDirector(source) && !Float.isNaN(deed.score())) {
            line.append(Component.translatable(KEY + "trace.weight", String.format(Locale.ROOT, "%.2f", deed.score())));
        }
        source.sendSuccess(() -> line, false);
        return 1;
    }

    private static DeedLog.Entry worthTelling(DeedLog deeds, long now) {
        DeedLog.Entry last = deeds.last();
        DeedLog.Entry refused = deeds.last(Deed.REFUSED);
        boolean mere = last != null && (last.deed() == Deed.HEEDED || last.deed() == Deed.CHARGED || last.deed() == Deed.UNMOVED);
        return mere && refused != null && now - refused.at() <= REFUSAL_FIRST ? refused : last;
    }
}
