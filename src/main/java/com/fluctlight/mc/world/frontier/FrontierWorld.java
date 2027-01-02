package com.fluctlight.mc.world.frontier;

import com.fluctlight.mc.core.arch.kit.CanopyBridgePrototype;
import com.fluctlight.mc.core.frontier.FrontierGround;
import com.fluctlight.mc.core.frontier.FrontierPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.stats.Stats;
import net.minecraft.util.Unit;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** A world with the frontier in it, as commands and events see it. */
public final class FrontierWorld {
    /** Toward the white tower. */
    private static final float WEST = 90.0f;

    private FrontierWorld() {
    }

    public static boolean isOne(ServerLevel level) {
        return level.getChunkSource().getGenerator() instanceof FrontierChunkGenerator;
    }

    /** The level of this server that has the frontier in it, or null. */
    public static ServerLevel of(MinecraftServer server) {
        if (isOne(server.overworld())) {
            return server.overworld();
        }
        for (ServerLevel level : server.getAllLevels()) {
            if (isOne(level)) {
                return level;
            }
        }
        return null;
    }

    /** The village between the walls flies no banner until it chooses one. */
    public static boolean isFreeVillage(ServerLevel level, BlockPos at) {
        return isOne(level) && FrontierPlan.isVillage(at.getX(), at.getZ());
    }

    public static Vec3 middleOfBridge() {
        return new Vec3(0.5, CanopyBridgePrototype.DECK, 0.5);
    }

    /** Has the land around a place ready before anybody is put there. */
    public static void prepare(ServerLevel level, BlockPos middle, int halfX, int halfZ) {
        ChunkPos at = new ChunkPos(middle);
        int radius = Math.max(halfX, halfZ) / 16 + 1;
        level.getChunkSource().addRegionTicket(TicketType.START, at, radius, Unit.INSTANCE);
        try {
            for (int x = middle.getX() - halfX >> 4; x <= middle.getX() + halfX >> 4; x++) {
                for (int z = middle.getZ() - halfZ >> 4; z <= middle.getZ() + halfZ >> 4; z++) {
                    level.getChunk(x, z);
                }
            }
        } finally {
            level.getChunkSource().removeRegionTicket(TicketType.START, at, radius, Unit.INSTANCE);
        }
    }

    // ---- Waking up ------------------------------------------------------------------------------------

    public static void register(IEventBus gameBus) {
        gameBus.addListener(FrontierWorld::onCreateSpawn);
        gameBus.addListener(FrontierWorld::onLogin);
    }

    private static BlockPos spawn() {
        int[] at = FrontierPlan.awakening();
        return new BlockPos(at[0], at[1], at[2]);
    }

    private static void onCreateSpawn(LevelEvent.CreateSpawnPosition event) {
        if (event.getLevel() instanceof ServerLevel level && isOne(level)) {
            event.getSettings().setSpawn(spawn(), FrontierPlan.awakeningLook()[0]);
            // Scattered around the square, somebody would begin on a roof
            level.getGameRules().getRule(GameRules.RULE_SPAWN_RADIUS).set(0, level.getServer());
            event.setCanceled(true);
        }
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isOne(player.serverLevel()) && player.blockPosition().closerThan(spawn(), 4.0)
                && player.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) == 0) {
            player.connection.teleport(player.getX(), player.getY(), player.getZ(), FrontierPlan.awakeningLook()[0], FrontierPlan.awakeningLook()[1]);
        }
    }

    /** Places one can be taken to: feet, and where to look. */
    public enum Place {
        /** On the deck beside the square, looking along the middle. */
        BRIDGE("bridge", -84, FrontierGround.PLAIN, 84, -135.0f, 4.0f),
        WHITE_GATE("white", -FrontierPlan.GATE_FRONT + 130, FrontierGround.PLAIN, 40, 90.0f, -18.0f),
        BLACK_GATE("black", FrontierPlan.GATE_FRONT - 130, FrontierGround.PLAIN, 40, -90.0f, -18.0f),
        VILLAGE("village", FrontierPlan.awakening()[0], FrontierPlan.awakening()[1], FrontierPlan.awakening()[2], FrontierPlan.awakeningLook()[0], FrontierPlan.awakeningLook()[1]),
        GORGE("gorge", -185, FrontierGround.PLAIN, -215, -60.0f, 18.0f),
        DOCK("dock", -40, FrontierGround.BANK, -286, -25.0f, -14.0f);

        private final String key;
        private final int x;
        private final int y;
        private final int z;
        private final float yaw;
        private final float pitch;

        Place(String key, int x, int y, int z, float yaw, float pitch) {
            this.key = key;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.pitch = pitch;
        }

        public String key() {
            return key;
        }

        public BlockPos at() {
            return new BlockPos(x, y, z);
        }

        public void bring(ServerPlayer player, ServerLevel level) {
            prepare(level, at(), 16, 16);
            player.teleportTo(level, x + 0.5, y, z + 0.5, yaw, pitch);
        }
    }
}
