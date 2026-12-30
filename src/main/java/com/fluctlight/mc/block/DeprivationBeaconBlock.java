package com.fluctlight.mc.block;

import com.fluctlight.mc.registry.ModBlockEntities;
import com.fluctlight.mc.world.DeprivationBeaconTracker;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class DeprivationBeaconBlock extends BaseEntityBlock {
    public static final MapCodec<DeprivationBeaconBlock> CODEC = simpleCodec(DeprivationBeaconBlock::new);
    public static final IntegerProperty POWER_LEVEL = IntegerProperty.create("power", 0, 2);

    public DeprivationBeaconBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(POWER_LEVEL, 2));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POWER_LEVEL);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
            int next = (state.getValue(POWER_LEVEL) + 1) % 3;
            level.setBlock(pos, state.setValue(POWER_LEVEL, next), Block.UPDATE_ALL);
            float intensity = intensityFor(next);
            DeprivationBeaconTracker.update(serverLevel, pos, intensity);
            String label = switch (next) {
                case 0 -> "OFF (0.0)";
                case 1 -> "LOW (0.5)";
                default -> "HIGH (1.0)";
            };
            player.displayClientMessage(Component.translatable("message.flickermark.beacon_mode", label), true);
            level.playSound(null, pos, next == 0 ? SoundEvents.BEACON_DEACTIVATE : SoundEvents.BEACON_POWER_SELECT,
                    SoundSource.BLOCKS, 0.7f, next == 2 ? 0.7f : 1.0f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel) {
            DeprivationBeaconTracker.remove(serverLevel, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DeprivationBeaconBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlockEntities.DEPRIVATION_BEACON.get(), DeprivationBeaconBlockEntity::tick);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("tooltip.flickermark.beacon.desc").withStyle(ChatFormatting.GOLD));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }

    public static float intensityFor(int powerLevel) {
        return switch (powerLevel) {
            case 1 -> 0.50f;
            case 2 -> 1.00f;
            default -> 0.00f;
        };
    }
}
