package com.fluctlight.mc.realm;

import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.realm.RealmAtlas;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

/** What villages and nations are called. */
public final class RealmText {
    private RealmText() {
    }

    /** Nobody has given it that name; it follows from the place, and is the same for everyone. */
    public static MutableComponent village(long settlement) {
        return Component.translatable("settlement.flickermark.name",
                        Component.translatable("settlement.flickermark.head." + RealmAtlas.nameHead(settlement)),
                        Component.translatable("settlement.flickermark.tail." + RealmAtlas.nameTail(settlement)))
                .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(RealmAtlas.villageStitchColor(settlement))));
    }

    public static MutableComponent nation(NationId nation) {
        return Component.translatable("nation.flickermark." + (nation == NationId.NONE ? "none" : nation.key()));
    }
}
