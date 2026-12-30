package com.fluctlight.mc.registry;

import com.fluctlight.mc.FluctlightMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The voices of groups as sound events of our own. In this jar each one only points to a vanilla sound
 * ({@code assets/flickermark/sounds.json}); a separate audio pack replaces those entries and needs no code.
 */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, FluctlightMod.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> HERD_ALARM = voice("society.herd.alarm");
    public static final DeferredHolder<SoundEvent, SoundEvent> VILLAGE_ALARM = voice("society.village.alarm");
    public static final DeferredHolder<SoundEvent, SoundEvent> PACK_CALL = voice("society.pack.call");
    public static final DeferredHolder<SoundEvent, SoundEvent> PACK_FEAST = voice("society.pack.feast");
    public static final DeferredHolder<SoundEvent, SoundEvent> SQUAD_CHARGE = voice("society.squad.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> SQUAD_ROUT = voice("society.squad.rout");
    public static final DeferredHolder<SoundEvent, SoundEvent> SQUAD_RALLY = voice("society.squad.rally");
    public static final DeferredHolder<SoundEvent, SoundEvent> SQUAD_VENGEANCE = voice("society.squad.vengeance");
    public static final DeferredHolder<SoundEvent, SoundEvent> SQUAD_DESERTION = voice("society.squad.desertion");
    public static final DeferredHolder<SoundEvent, SoundEvent> HORDE_GROAN = voice("society.horde.groan");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARCHER_RATTLE = voice("society.archers.rattle");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPIDER_SKITTER = voice("society.spider.skitter");
    public static final DeferredHolder<SoundEvent, SoundEvent> SILVERFISH_ALARM = voice("society.silverfish.alarm");
    public static final DeferredHolder<SoundEvent, SoundEvent> HIVE_ALARM = voice("society.hive.alarm");
    public static final DeferredHolder<SoundEvent, SoundEvent> PARROT_WARNING = voice("society.parrot.warning");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALLAY_COMFORT = voice("society.allay.comfort");
    public static final DeferredHolder<SoundEvent, SoundEvent> POD_CALL = voice("society.pod.call");
    public static final DeferredHolder<SoundEvent, SoundEvent> FROG_WARNING = voice("society.frog.warning");
    public static final DeferredHolder<SoundEvent, SoundEvent> TURTLE_WARNING = voice("society.turtle.warning");
    public static final DeferredHolder<SoundEvent, SoundEvent> GARRISON_VENGEANCE = voice("society.garrison.vengeance");
    public static final DeferredHolder<SoundEvent, SoundEvent> GARRISON_RALLY = voice("society.garrison.rally");

    private ModSounds() {
    }

    private static DeferredHolder<SoundEvent, SoundEvent> voice(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, name)));
    }
}
