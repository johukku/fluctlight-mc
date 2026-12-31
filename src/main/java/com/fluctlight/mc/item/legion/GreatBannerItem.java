package com.fluctlight.mc.item.legion;

import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.entity.legion.BattleBannerEntity;
import com.fluctlight.mc.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The great banner of one of the realms, four meters high. A soldier carries it with both hands; a player can plant it
 * in the ground, where it stands until someone knocks it over or takes it along.
 */
public final class GreatBannerItem extends Item {
    private final NationId nation;

    public GreatBannerItem(NationId nation, Properties properties) {
        super(properties);
        this.nation = nation;
    }

    /** The banner of this nation. Those without one of their own march under the lamp. */
    public static ItemStack of(NationId nation) {
        return new ItemStack(nation == NationId.ORDVARG ? ModItems.ORDVARG_GREAT_BANNER.get() : ModItems.CANDELIS_GREAT_BANNER.get());
    }

    public NationId nation() {
        return nation;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
        if (context.getClickedFace() != net.minecraft.core.Direction.UP
                || !context.getLevel().getBlockState(pos).getCollisionShape(context.getLevel(), pos).isEmpty()) {
            return InteractionResult.PASS;
        }
        if (context.getLevel() instanceof ServerLevel level) {
            Vec3 at = new Vec3(context.getClickLocation().x, pos.getY(), context.getClickLocation().z);
            if (BattleBannerEntity.plant(level, at, context.getRotation() + 180.0f, nation) == null) {
                return InteractionResult.FAIL;
            }
            level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.0f, 0.8f);
            if (context.getPlayer() == null || !context.getPlayer().hasInfiniteMaterials()) {
                context.getItemInHand().shrink(1);
            }
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        RealmArms.tellOrigin(this, tooltip);
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
