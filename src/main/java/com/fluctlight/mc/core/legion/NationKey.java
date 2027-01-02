package com.fluctlight.mc.core.legion;

import java.util.Locale;
import java.util.Map;

/**
 * The name of a nation as it is written down. {@link NationId} knows the four that came with the game and counts them in
 * a byte; a data pack may bring more, and those have only their name. So whatever is read is kept, even if nobody here
 * has heard of it: a world that is opened without the pack must not lose the nation for good.
 *
 * The bytes 1 to 4 stay what they are. Names that were once written differently are read, and never written again.
 */
public record NationKey(String key) {
    public static final NationKey NONE = new NationKey("");
    public static final NationKey CANDELIS = of(NationId.CANDELIS);
    public static final NationKey ORDVARG = of(NationId.ORDVARG);
    public static final NationKey TIDEMARE = of(NationId.TIDEMARE);
    public static final NationKey SWAIN = of(NationId.SWAIN);

    /** Long enough for any name, and no longer than a book of villages can bear. */
    public static final int LONGEST = 64;
    private static final Map<String, String> FORMER = Map.of("tidemar", "tidemare", "swayn", "swain");
    /** Ours, past and present: nobody has to write them. */
    private static final String[] OWN = {"flickermark:", "fluctlight:"};

    public NationKey {
        if (!key.isEmpty() && !isName(key)) {
            throw new IllegalArgumentException("no name for a nation: " + key);
        }
    }

    public static NationKey of(NationId nation) {
        return nation == NationId.NONE ? NONE : new NationKey(nation.key());
    }

    /** NONE only for what is no name at all, null included. Somebody else's nation keeps the name of its pack. */
    public static NationKey parse(String written) {
        if (written == null) {
            return NONE;
        }
        String name = written.strip().toLowerCase(Locale.ROOT);
        for (String own : OWN) {
            name = name.startsWith(own) ? name.substring(own.length()) : name;
        }
        name = FORMER.getOrDefault(name, name);
        return isName(name) ? new NationKey(name) : NONE;
    }

    /** What the byte of an older world means. */
    public static NationKey fromId(int id) {
        return of(NationId.fromId(id));
    }

    private static boolean isName(String s) {
        int colon = s.indexOf(':');
        if (s.isEmpty() || s.length() > LONGEST || colon == 0 || colon == s.length() - 1 || colon != s.lastIndexOf(':')) {
            return false;
        }
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            boolean plain = c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.';
            if (!plain && i != colon && !(c == '/' && i > colon && colon > 0)) {
                return false;
            }
        }
        return true;
    }

    public boolean isNone() {
        return key.isEmpty();
    }

    /** The built-in nation of that name, or NONE: then only the key says who it is. */
    public NationId id() {
        return NationId.fromKey(key);
    }

    /** One of the four that have a byte. */
    public boolean isBuiltIn() {
        return id() != NationId.NONE;
    }

    /** What is written down: always the present name. */
    @Override
    public String toString() {
        return key;
    }
}
