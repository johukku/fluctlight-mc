package com.fluctlight.mc.attachment;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.core.FluctlightState;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

public final class FluctlightAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, FluctlightMod.MOD_ID);

    public static final Supplier<AttachmentType<FluctlightState>> FLUCTLIGHT =
            ATTACHMENT_TYPES.register("fluctlight_state", () ->
                    AttachmentType.builder(FluctlightState::new)
                            .serialize(new FluctlightStateSerializer())
                            .build()
            );

    private FluctlightAttachments() {
    }

    private static final class FluctlightStateSerializer implements IAttachmentSerializer<CompoundTag, FluctlightState> {
        @Override
        public FluctlightState read(IAttachmentHolder holder, CompoundTag tag, HolderLookup.Provider provider) {
            FluctlightState s = new FluctlightState();
            s.x = tag.getFloat("x");
            s.c = tag.getFloat("c");
            s.xPrev = tag.getFloat("xPrev");
            s.cPrev = tag.getFloat("cPrev");
            s.rAvg = tag.getFloat("rAvg");
            s.integrity = tag.contains("integrity") ? tag.getFloat("integrity") : 0.55f;
            s.rewriteThreshold = tag.contains("rewriteThreshold") ? tag.getFloat("rewriteThreshold") : 1.10f;
            s.crisisAcc = tag.getFloat("crisisAcc");
            s.fractureCount = tag.getShort("fractureCount");
            s.stigmaLevel = tag.getByte("stigmaLevel");
            s.rewriteCooldown = tag.getShort("rewriteCooldown");
            s.rewardFreeze = tag.getByte("rewardFreeze");
            s.threatRaw = tag.getFloat("threatRaw");
            s.pendingCuriosity = tag.getFloat("pendingCuriosity");
            s.beaconDeficit = tag.getFloat("beaconDeficit");
            s.activeCmd = tag.getByte("activeCmd");
            s.cmdDwell = tag.getShort("cmdDwell");
            s.targetUuidMost = tag.getLong("targetUuidMost");
            s.targetUuidLeast = tag.getLong("targetUuidLeast");
            s.helpedCount = tag.getInt("helpedCount");
            s.harmedCount = tag.getInt("harmedCount");
            s.archetype = tag.getByte("archetype");
            s.initialized = tag.getBoolean("initialized");

            ListTag links = tag.getList("links", Tag.TAG_COMPOUND);
            int n = Math.min(links.size(), FluctlightState.MAX_LINKS);
            s.count = n;
            for (int i = 0; i < n; i++) {
                CompoundTag lt = links.getCompound(i);
                s.uuidMost[i] = lt.getLong("um");
                s.uuidLeast[i] = lt.getLong("ul");
                s.lambda[i] = lt.getFloat("l");
                s.lambdaEval[i] = lt.getFloat("le");
                s.baselineLambda[i] = lt.getFloat("lb");
                s.xOtherPrev[i] = lt.getFloat("xop");
                s.xOtherCurr[i] = lt.getFloat("xoc");
                s.eTrace[i] = lt.getFloat("e");
                s.lastSeenAge[i] = lt.getFloat("age");
                s.seenCount[i] = lt.getInt("sc");
            }
            s.sanitize();
            return s;
        }

        @Override
        public CompoundTag write(FluctlightState s, HolderLookup.Provider provider) {
            CompoundTag tag = new CompoundTag();
            tag.putFloat("x", s.x);
            tag.putFloat("c", s.c);
            tag.putFloat("xPrev", s.xPrev);
            tag.putFloat("cPrev", s.cPrev);
            tag.putFloat("rAvg", s.rAvg);
            tag.putFloat("integrity", s.integrity);
            tag.putFloat("rewriteThreshold", s.rewriteThreshold);
            tag.putFloat("crisisAcc", s.crisisAcc);
            tag.putShort("fractureCount", s.fractureCount);
            tag.putByte("stigmaLevel", s.stigmaLevel);
            tag.putShort("rewriteCooldown", s.rewriteCooldown);
            tag.putByte("rewardFreeze", s.rewardFreeze);
            tag.putFloat("threatRaw", s.threatRaw);
            tag.putFloat("pendingCuriosity", s.pendingCuriosity);
            tag.putFloat("beaconDeficit", s.beaconDeficit);
            tag.putByte("activeCmd", s.activeCmd);
            tag.putShort("cmdDwell", s.cmdDwell);
            tag.putLong("targetUuidMost", s.targetUuidMost);
            tag.putLong("targetUuidLeast", s.targetUuidLeast);
            tag.putInt("helpedCount", s.helpedCount);
            tag.putInt("harmedCount", s.harmedCount);
            tag.putByte("archetype", s.archetype);
            tag.putBoolean("initialized", s.initialized);

            ListTag links = new ListTag();
            for (int i = 0; i < s.count; i++) {
                CompoundTag lt = new CompoundTag();
                lt.putLong("um", s.uuidMost[i]);
                lt.putLong("ul", s.uuidLeast[i]);
                lt.putFloat("l", s.lambda[i]);
                lt.putFloat("le", s.lambdaEval[i]);
                lt.putFloat("lb", s.baselineLambda[i]);
                lt.putFloat("xop", s.xOtherPrev[i]);
                lt.putFloat("xoc", s.xOtherCurr[i]);
                lt.putFloat("e", s.eTrace[i]);
                lt.putFloat("age", s.lastSeenAge[i]);
                lt.putInt("sc", s.seenCount[i]);
                links.add(lt);
            }
            tag.put("links", links);
            return tag;
        }
    }
}
