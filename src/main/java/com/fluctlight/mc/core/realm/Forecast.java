package com.fluctlight.mc.core.realm;

import com.fluctlight.mc.core.legion.NationId;

import java.util.List;

/**
 * How it will go if nothing else happens.
 *
 * @param steps      the banner on each of the coming dawns
 * @param avertIn    after how many dawns it is at half-mast for the first time; -1 if that is not to be seen
 * @param releaseIn  after how many dawns the mast is bare; -1 if it does not come to that
 * @param raiseIn    after how many dawns another banner is up; 0 for at once, -1 if none is
 * @param banner     which one, or, if none is raised, the one that draws it most
 * @param attraction how much
 * @param lambda     what the village thinks of its nation today
 * @param will       how stubborn it is
 */
public record Forecast(List<Step> steps, int avertIn, int releaseIn, int raiseIn, NationId banner, float attraction,
                       float lambda, float will) {
    /** @param in how many dawns from now, beginning with 1 */
    public record Step(int in, BannerStage stage, NationId sovereign) {
    }

    /** The first letter of every stage, for a line of its own: H, ?, A, R. A raised banner is H again. */
    public String sequence() {
        StringBuilder out = new StringBuilder();
        for (Step s : steps) {
            out.append(switch (s.stage()) {
                case HOLD -> 'H';
                case HESITATE -> '?';
                case AVERT -> 'A';
                case RELEASE -> 'R';
            });
        }
        return out.toString();
    }
}
