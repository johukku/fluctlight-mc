package com.fluctlight.mc.client.atmosphere;

import com.fluctlight.mc.FluctlightMod;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;

/** Whether somebody else is painting the sky. Asks Iris or Oculus if one of them is there, and needs neither. */
final class ShaderPacks {
    private static final long EVERY = 1_000_000_000L;
    private static Object api;
    private static Method inUse;
    private static boolean looked;
    private static boolean known;
    private static long next;

    private ShaderPacks() {
    }

    static boolean inUse() {
        if (!looked) {
            looked = true;
            find();
        }
        if (inUse == null) {
            return false;
        }
        long now = System.nanoTime();
        if (now - next >= 0) {
            next = now + EVERY;
            try {
                known = (boolean) inUse.invoke(api);
            } catch (ReflectiveOperationException | RuntimeException e) {
                FluctlightMod.LOGGER.warn("Cannot ask whether a shader pack is in use; taking it for granted", e);
                inUse = null;
                known = false;
            }
        }
        return known;
    }

    private static void find() {
        if (!ModList.get().isLoaded("iris") && !ModList.get().isLoaded("oculus")) {
            return;
        }
        try {
            Class<?> type = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            api = type.getMethod("getInstance").invoke(null);
            inUse = type.getMethod("isShaderPackInUse");
            next = System.nanoTime();
        } catch (ReflectiveOperationException | LinkageError e) {
            FluctlightMod.LOGGER.warn("A shader loader without the usual door; the atmosphere stays as it is", e);
        }
    }
}
