package com.fluctlight.mc.society;

import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.registry.ModSounds;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.raid.Raider;

import java.util.function.Supplier;

/**
 * How a group makes itself heard and seen by players. Only the outward sign: what the others learn from a call is
 * decided by {@link SocietyDirector}, whatever it sounds like.
 */
enum SocialVoice {
    HERD_ALARM(ModSounds.HERD_ALARM, 1.0f, ParticleTypes.NOTE, 1),
    VILLAGE_ALARM(ModSounds.VILLAGE_ALARM, 1.0f, ParticleTypes.NOTE, 1),
    RELIEF(() -> SoundEvents.VILLAGER_YES, 0.5f, ParticleTypes.HAPPY_VILLAGER, 2),
    PACK_CALL(ModSounds.PACK_CALL, 1.4f, null, 0),
    PACK_FEAST(ModSounds.PACK_FEAST, 0.7f, ParticleTypes.HAPPY_VILLAGER, 3),
    SQUAD_CHARGE(ModSounds.SQUAD_CHARGE, 1.4f, null, 0),
    SQUAD_ROUT(ModSounds.SQUAD_ROUT, 1.0f, ParticleTypes.CLOUD, 4),
    SQUAD_RALLY(ModSounds.SQUAD_RALLY, 1.6f, ParticleTypes.HAPPY_VILLAGER, 5),
    SQUAD_VENGEANCE(ModSounds.SQUAD_VENGEANCE, 1.2f, ParticleTypes.ANGRY_VILLAGER, 3),
    SQUAD_DESERTION(ModSounds.SQUAD_DESERTION, 1.0f, ParticleTypes.SMOKE, 6),
    HORDE_GROAN(ModSounds.HORDE_GROAN, 1.3f, ParticleTypes.SNEEZE, 6),
    ARCHER_RATTLE(ModSounds.ARCHER_RATTLE, 1.0f, ParticleTypes.WHITE_SMOKE, 4),
    /** Hardly more than a breath. What gives cave spiders away is that all of them move at once. */
    SPIDER_SKITTER(ModSounds.SPIDER_SKITTER, 0.25f, null, 0),
    SILVERFISH_ALARM(ModSounds.SILVERFISH_ALARM, 0.8f, ParticleTypes.INFESTED, 5),
    HIVE_ALARM(ModSounds.HIVE_ALARM, 1.0f, ParticleTypes.ANGRY_VILLAGER, 2),
    PARROT_WARNING(ModSounds.PARROT_WARNING, 1.2f, ParticleTypes.NOTE, 2),
    ALLAY_COMFORT(ModSounds.ALLAY_COMFORT, 0.6f, ParticleTypes.NOTE, 1),
    POD_CALL(ModSounds.POD_CALL, 1.0f, ParticleTypes.HAPPY_VILLAGER, 4),
    FROG_WARNING(ModSounds.FROG_WARNING, 1.0f, ParticleTypes.NOTE, 1),
    TURTLE_WARNING(ModSounds.TURTLE_WARNING, 1.0f, ParticleTypes.NOTE, 1),
    GARRISON_VENGEANCE(ModSounds.GARRISON_VENGEANCE, 1.4f, ParticleTypes.ANGRY_VILLAGER, 3),
    GARRISON_RALLY(ModSounds.GARRISON_RALLY, 1.0f, ParticleTypes.BUBBLE, 6);

    private final Supplier<SoundEvent> sound;
    private final float volume;
    private final ParticleOptions sign;
    private final int count;

    SocialVoice(Supplier<SoundEvent> sound, float volume, ParticleOptions sign, int count) {
        this.sound = sound;
        this.volume = volume;
        this.sign = sign;
        this.count = count;
    }

    /** White has a horn and a bell, black only its step. */
    private void utterAsSoldier(RetainerEntity soldier, float pitch) {
        boolean white = soldier.nation() != NationId.ORDVARG;
        switch (this) {
            case SQUAD_CHARGE, SQUAD_RALLY, SQUAD_VENGEANCE ->
                    soldier.playSound((white ? ModSounds.LEGION_HORN : ModSounds.LEGION_MARCH).get(), volume, pitch);
            case SQUAD_ROUT, SQUAD_DESERTION -> {
                if (white) {
                    soldier.playSound(ModSounds.LEGION_BELL.get(), volume, pitch);
                } else {
                    soldier.playAmbientSound();
                }
            }
            default -> soldier.playAmbientSound();
        }
    }

    void utter(Mob mob) {
        float pitch = (mob.isBaby() ? 1.4f : 1.0f) + (mob.getRandom().nextFloat() - 0.5f) * 0.15f;
        if (mob instanceof RetainerEntity soldier) {
            utterAsSoldier(soldier, pitch);
        } else if (this == HERD_ALARM && mob.getType() != EntityType.SHEEP || this == PACK_CALL && mob.getType() != EntityType.WOLF) {
            mob.playAmbientSound(); // hens do not bleat, and foxes do not howl
        } else if (this == PACK_FEAST && mob.getType() != EntityType.WOLF) {
            mob.playSound(SoundEvents.GENERIC_EAT, volume, pitch);
        } else if (this == VILLAGE_ALARM && !(mob instanceof AbstractVillager)) {
            mob.playSound(mob instanceof IronGolem ? SoundEvents.IRON_GOLEM_STEP : SoundEvents.SNOW_GOLEM_AMBIENT, volume, pitch);
        } else if ((this == SQUAD_CHARGE || this == SQUAD_VENGEANCE) && mob instanceof Raider raider && mob.getType() != EntityType.PILLAGER) {
            mob.playSound(raider.getCelebrateSound(), volume, pitch); // each kind shouts in its own voice
        } else if ((this == SQUAD_ROUT || this == SQUAD_DESERTION) && mob.getType() != EntityType.PILLAGER) {
            mob.playAmbientSound();
        } else if (this == HORDE_GROAN && mob.getType() != EntityType.ZOMBIE || this == ARCHER_RATTLE && mob.getType() != EntityType.SKELETON) {
            mob.playAmbientSound(); // a husk is hoarse, a drowned gurgles
        } else {
            mob.playSound(sound.get(), volume, pitch);
        }
        if (sign != null && mob.level() instanceof ServerLevel level) {
            level.sendParticles(sign, mob.getX(), mob.getEyeY() + 0.5, mob.getZ(), count, 0.25, 0.15, 0.25, 0.02);
        }
    }
}
