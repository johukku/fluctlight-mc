package com.fluctlight.mc.core.realm;

/**
 * One of the village who does not go along with the new banner.
 *
 * @param lambda   what the old nation means to this one personally
 * @param departed has left for the old country
 */
public record Dissenter(long most, long least, String name, float lambda, float will, boolean departed) {
    public Dissenter(long most, long least, String name, float lambda, float will) {
        this(most, least, name, lambda, will, false);
    }

    Dissenter gone() {
        return new Dissenter(most, least, name, lambda, will, true);
    }
}
