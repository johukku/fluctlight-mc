package com.fluctlight.mc.registry;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.entity.TossedItem;
import com.fluctlight.mc.entity.legion.BannerStandEntity;
import com.fluctlight.mc.entity.legion.BattleBannerEntity;
import com.fluctlight.mc.entity.legion.RealmBolt;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.entity.legion.WarhorseEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, FluctlightMod.MOD_ID);

    /** In the air for two seconds at most, and never written into a world. */
    public static final DeferredHolder<EntityType<?>, EntityType<TossedItem>> TOSSED_ITEM = ENTITY_TYPES.register("tossed_item",
            () -> EntityType.Builder.<TossedItem>of(TossedItem::new, MobCategory.MISC)
                    .sized(0.25f, 0.25f).noSave().clientTrackingRange(4).updateInterval(10).build("tossed_item"));

    public static final DeferredHolder<EntityType<?>, EntityType<RetainerEntity>> LAMPBEARER_LANCER = retainer(LegionClass.LAMPBEARER_LANCER);
    public static final DeferredHolder<EntityType<?>, EntityType<RetainerEntity>> VIGIL_SHIELD = retainer(LegionClass.VIGIL_SHIELD);
    public static final DeferredHolder<EntityType<?>, EntityType<RetainerEntity>> BELL_ARCHER = retainer(LegionClass.BELL_ARCHER);
    public static final DeferredHolder<EntityType<?>, EntityType<RetainerEntity>> OBSIDIAN_VANGUARD = retainer(LegionClass.OBSIDIAN_VANGUARD);
    public static final DeferredHolder<EntityType<?>, EntityType<RetainerEntity>> IRONGATE_HALBERDIER = retainer(LegionClass.IRONGATE_HALBERDIER);
    public static final DeferredHolder<EntityType<?>, EntityType<RetainerEntity>> OBSIDIAN_CLEAVER = retainer(LegionClass.OBSIDIAN_CLEAVER);
    public static final DeferredHolder<EntityType<?>, EntityType<RetainerEntity>> SILENT_VOLLEY = retainer(LegionClass.SILENT_VOLLEY);
    public static final DeferredHolder<EntityType<?>, EntityType<RetainerEntity>> CANDELIS_STANDARD_BEARER = retainer(LegionClass.STANDARD_BEARER, NationId.CANDELIS);
    public static final DeferredHolder<EntityType<?>, EntityType<RetainerEntity>> ORDVARG_STANDARD_BEARER = retainer(LegionClass.STANDARD_BEARER, NationId.ORDVARG);

    /** Seen from 160 blocks away, like those who ride it. */
    public static final DeferredHolder<EntityType<?>, EntityType<WarhorseEntity>> WHITE_WARHORSE = ENTITY_TYPES.register("white_warhorse",
            () -> EntityType.Builder.of(WarhorseEntity::new, MobCategory.MISC)
                    .sized(1.4f, 1.75f).eyeHeight(1.65f).passengerAttachments(new Vec3(0.0, 1.42, -0.12))
                    .clientTrackingRange(10).updateInterval(1).build("white_warhorse"));

    public static final DeferredHolder<EntityType<?>, EntityType<RealmBolt>> REALM_BOLT = ENTITY_TYPES.register("realm_bolt",
            () -> EntityType.Builder.<RealmBolt>of(RealmBolt::new, MobCategory.MISC)
                    .sized(0.4f, 0.4f).clientTrackingRange(8).updateInterval(10).build("realm_bolt"));

    /** A great banner that stands on its own, falls, or lies in the mud. */
    public static final DeferredHolder<EntityType<?>, EntityType<BattleBannerEntity>> BATTLE_BANNER = ENTITY_TYPES.register("battle_banner",
            () -> EntityType.Builder.<BattleBannerEntity>of(BattleBannerEntity::new, MobCategory.MISC)
                    .sized(0.8f, 0.8f).fireImmune().clientTrackingRange(10).updateInterval(4).build("battle_banner"));

    /** The mast of a village: no block, and only one for each. */
    public static final DeferredHolder<EntityType<?>, EntityType<BannerStandEntity>> BANNER_STAND = ENTITY_TYPES.register("banner_stand",
            () -> EntityType.Builder.<BannerStandEntity>of(BannerStandEntity::new, MobCategory.MISC)
                    .sized(0.5f, 2.6f).fireImmune().clientTrackingRange(12).updateInterval(20).build("banner_stand"));

    private static DeferredHolder<EntityType<?>, EntityType<RetainerEntity>> retainer(LegionClass c) {
        return retainer(c, c.nation());
    }

    private static DeferredHolder<EntityType<?>, EntityType<RetainerEntity>> retainer(LegionClass c, NationId homeland) {
        String key = c.key(homeland);
        return ENTITY_TYPES.register(key, () -> EntityType.Builder.<RetainerEntity>of((type, level) -> new RetainerEntity(type, level, c, homeland), MobCategory.MISC)
                .sized(0.6f, 1.95f).eyeHeight(1.7f).ridingOffset(-0.6f)
                .clientTrackingRange(10).updateInterval(2).build(key));
    }

    public static EntityType<RetainerEntity> typeOf(LegionClass c) {
        return typeOf(c, c.nation());
    }

    /** For those that both armies have, the one that serves this nation. */
    public static EntityType<RetainerEntity> typeOf(LegionClass c, NationId homeland) {
        return switch (c) {
            case LAMPBEARER_LANCER -> LAMPBEARER_LANCER.get();
            case VIGIL_SHIELD -> VIGIL_SHIELD.get();
            case BELL_ARCHER -> BELL_ARCHER.get();
            case OBSIDIAN_VANGUARD -> OBSIDIAN_VANGUARD.get();
            case IRONGATE_HALBERDIER -> IRONGATE_HALBERDIER.get();
            case OBSIDIAN_CLEAVER -> OBSIDIAN_CLEAVER.get();
            case SILENT_VOLLEY -> SILENT_VOLLEY.get();
            case STANDARD_BEARER -> homeland == NationId.ORDVARG ? ORDVARG_STANDARD_BEARER.get() : CANDELIS_STANDARD_BEARER.get();
        };
    }

    /** On the mod event bus. */
    public static void createAttributes(EntityAttributeCreationEvent event) {
        for (LegionClass c : LegionClass.values()) {
            if (c.nation() != NationId.NONE) {
                event.put(typeOf(c, c.nation()), RetainerEntity.attributes(c).build());
            }
        }
        event.put(CANDELIS_STANDARD_BEARER.get(), RetainerEntity.attributes(LegionClass.STANDARD_BEARER).build());
        event.put(ORDVARG_STANDARD_BEARER.get(), RetainerEntity.attributes(LegionClass.STANDARD_BEARER).build());
        event.put(WHITE_WARHORSE.get(), WarhorseEntity.attributes().build());
    }

    private ModEntities() {
    }
}
