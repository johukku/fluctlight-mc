package com.fluctlight.mc.command;

import com.fluctlight.mc.ai.body.SafeGround;
import com.fluctlight.mc.core.arch.kit.CanopyBridgePrototype;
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
import com.fluctlight.mc.world.arch.SurvivalSlicePlacer;
import com.fluctlight.mc.world.frontier.FrontierWorld;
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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * {@code /fmark}: for those who direct a battle, and for anyone who wants to know why a soldier did what it did.
 * It draws up lines, holds them still for a picture and lets a banner fall. It gives no orders: once they stand there,
 * what happens is up to the soldiers. Villages and nations are in {@link RealmCommand}.
 */
public final class FmarkCommand {
    private static final String KEY = "commands.flickermark.fmark.";
    private static final int DIRECTOR = 2;
    /** The largest armies are drawn up nearly two hundred blocks wide, and do not stay where they were. */
    private static final double CLEARS = 256.0;
    private static final double BANNER_WITHIN = 128.0;
    /** A refusal is what people ask about: for so long it is told before a charge that came after it. */
    private static final long REFUSAL_FIRST = 200L;

    /** Whoever is this close to the middle of the bridge can see what happens there. */
    private static final double ON_THE_BRIDGE = 130.0;

    private static final SimpleCommandExceptionType NO_FRONTIER = error("frontier.elsewhere");
    private static final SimpleCommandExceptionType NO_NATURE = error("slice.elsewhere");
    private static final SimpleCommandExceptionType NO_DEPTH = error("slice.no_room");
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
                                .executes(c -> trace(c.getSource(), EntityArgument.getEntity(c, "target")))))
                .then(frontier())
                .then(slice())
                .then(RealmCommand.nation())
                .then(RealmCommand.village()));
    }

    static boolean isDirector(CommandSourceStack source) {
        return source.hasPermission(DIRECTOR);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> start() {
        return Commands.literal("start")
                .then(Commands.literal(NationId.CANDELIS.key())
                        .then(Commands.argument("white", IntegerArgumentType.integer(1, BattlePlan.MOST))
                                .then(Commands.literal("vs")
                                        .then(Commands.literal(NationId.ORDVARG.key())
                                                .then(orInValley(Commands.argument("black", IntegerArgumentType.integer(1, BattlePlan.MOST)), false)
                                                        .then(Commands.literal("at")
                                                                .then(orInValley(Commands.argument("pos", BlockPosArgument.blockPos()), true))))))));
    }

    private static <T extends ArgumentBuilder<CommandSourceStack, T>> T orInValley(T node, boolean placed) {
        node.executes(c -> start(c, placed, Field.OPEN)).then(Commands.literal("valley").executes(c -> start(c, placed, Field.VALLEY)));
        // The bridge is where it is
        return placed ? node : node.then(Commands.literal("bridge").executes(c -> start(c, false, Field.BRIDGE)));
    }

    /** What lies under the two lines. */
    private enum Field {
        OPEN, VALLEY, BRIDGE
    }

    private static LiteralArgumentBuilder<CommandSourceStack> frontier() {
        LiteralArgumentBuilder<CommandSourceStack> out = Commands.literal("frontier").requires(FmarkCommand::isDirector);
        for (FrontierWorld.Place place : FrontierWorld.Place.values()) {
            out.then(Commands.literal(place.key()).executes(c -> visit(c.getSource(), place)));
        }
        return out;
    }

    private static int visit(CommandSourceStack source, FrontierWorld.Place place) throws CommandSyntaxException {
        ServerLevel level = frontierOf(source);
        place.bring(source.getPlayerOrException(), level);
        source.sendSuccess(() -> Component.translatable(KEY + "frontier." + place.key()), false);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> slice() {
        LiteralArgumentBuilder<CommandSourceStack> out = Commands.literal("slice").requires(FmarkCommand::isDirector);
        for (SurvivalSlicePlacer.Piece piece : SurvivalSlicePlacer.Piece.values()) {
            out.then(Commands.literal(piece.key()).executes(c -> build(c.getSource(), piece)));
        }
        return out;
    }

    /** Right here, in whatever land there is. Nations live in natural worlds only, and so do their towns. */
    private static int build(CommandSourceStack source, SurvivalSlicePlacer.Piece piece) throws CommandSyntaxException {
        ServerLevel level = source.getLevel();
        if (!level.dimensionType().natural()) {
            throw NO_NATURE.create();
        }
        if (SurvivalSlicePlacer.place(level, BlockPos.containing(source.getPosition()), piece) == null) {
            throw NO_DEPTH.create();
        }
        source.sendSuccess(() -> Component.translatable(KEY + "slice." + piece.key()), true);
        return 1;
    }

    private static ServerLevel frontierOf(CommandSourceStack source) throws CommandSyntaxException {
        ServerLevel level = FrontierWorld.of(source.getServer());
        if (level == null) {
            throw NO_FRONTIER.create();
        }
        return level;
    }

    // ---- Battle ---------------------------------------------------------------------------------------

    /** @return how many soldiers stand there now */
    private static int start(CommandContext<CommandSourceStack> c, boolean placed, Field field) throws CommandSyntaxException {
        CommandSourceStack source = c.getSource();
        boolean valley = field == Field.VALLEY;
        ServerLevel level = field == Field.BRIDGE ? frontierOf(source) : source.getLevel();
        BlockPos at = placed ? BlockPosArgument.getLoadedBlockPos(c, "pos") : BlockPos.containing(source.getPosition());
        int white = IntegerArgumentType.getInteger(c, "white");
        int black = IntegerArgumentType.getInteger(c, "black");
        Vec3 left;
        Vec3 right;
        if (valley) {
            TwinGateValley.Site site = TwinGateValley.place(level, at);
            left = site.whiteLine();
            right = site.blackLine();
            liftOut(source.getEntity(), level);
        } else {
            Vec3 middle = Vec3.atBottomCenterOf(at);
            if (field == Field.BRIDGE) {
                middle = FrontierWorld.middleOfBridge();
                FrontierWorld.prepare(level, BlockPos.containing(middle), CanopyBridgePrototype.SQUARE_X, CanopyBridgePrototype.SQUARE_Z);
                if (source.getEntity() instanceof ServerPlayer player && (player.level() != level || player.distanceToSqr(middle) > ON_THE_BRIDGE * ON_THE_BRIDGE)) {
                    FrontierWorld.Place.BRIDGE.bring(player, level);
                }
            }
            double half = BattlePlan.apartFor(Math.max(white, black)) / 2.0;
            left = middle.add(-half, 0.0, 0.0);
            right = middle.add(half, 0.0, 0.0);
        }
        BattleMuster.Side candelis = BattleMuster.draw(level, NationId.CANDELIS, white, left, right, BattlePlan.abreastFor(white, valley));
        BattleMuster.Side ordvarg = BattleMuster.draw(level, NationId.ORDVARG, black, right, left, BattlePlan.abreastFor(black, valley));
        int standing = candelis.soldiers().size() + ordvarg.soldiers().size();
        if (standing == 0) {
            throw NO_ROOM.create();
        }
        BattleMuster.meet(candelis, ordvarg);
        source.sendSuccess(() -> Component.translatable(KEY + "battle.start", candelis.soldiers().size(), ordvarg.soldiers().size()), true);
        int missing = candelis.withoutPlace() + ordvarg.withoutPlace();
        if (missing > 0) {
            source.sendSuccess(() -> Component.translatable(KEY + "battle.without_place", missing), false);
        }
        return standing;
    }

    /** Whoever stood where a pier or a bank is now, stands on the nearest floor; on the roof only if there is no other. */
    private static void liftOut(Entity who, ServerLevel level) {
        if (who != null && who.level() == level && !who.isSpectator()) {
            SafeGround.liftOut(level, who);
        }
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
