package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.FluctlightState;

/**
 * The one place where someone weighs a call of its group against its own heart. A call is a word that was heard,
 * nothing more: it moves no relationship, and it can be refused.
 */
public final class OrderGate {
    private OrderGate() {
    }

    /**
     * @param callerLambda what the one who calls means to this member (0 if nobody in particular)
     * @param targetLambda what the one it is about means to it (0 if the call is not directed at anyone)
     */
    public static float score(FluctlightState self, float callerLambda, float targetLambda) {
        return 0.42f + 0.45f * Math.max(0.0f, self.allegiance.groupLambda) + 0.20f * Math.max(0.0f, callerLambda)
                + 0.10f * self.willTrait - 0.35f * self.x - 0.80f * Math.max(0.0f, targetLambda);
    }

    public static boolean obeys(FluctlightState self, float callerLambda, float targetLambda) {
        return self.allegiance.groupLambda >= Allegiance.ESTRANGED
                && score(self, callerLambda, targetLambda) > self.intentScore;
    }
}
