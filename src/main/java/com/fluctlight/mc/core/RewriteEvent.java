package com.fluctlight.mc.core;

/**
 * Emitted when a mob triggers a self-rewrite event (either fracture or crystallization).
 */
public record RewriteEvent(
        long targetUuidMost,
        long targetUuidLeast,
        boolean crystallized,
        float oldLambda,
        float newLambda,
        short fractureCount,
        byte stigmaLevel
) {
}
