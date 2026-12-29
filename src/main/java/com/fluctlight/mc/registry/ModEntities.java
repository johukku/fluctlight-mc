package com.fluctlight.mc.registry;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.entity.TossedItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, FluctlightMod.MOD_ID);

    /** In the air for two seconds at most, and never written into a world. */
    public static final DeferredHolder<EntityType<?>, EntityType<TossedItem>> TOSSED_ITEM = ENTITY_TYPES.register("tossed_item",
            () -> EntityType.Builder.<TossedItem>of(TossedItem::new, MobCategory.MISC)
                    .sized(0.25f, 0.25f).noSave().clientTrackingRange(4).updateInterval(10).build("tossed_item"));

    private ModEntities() {
    }
}
