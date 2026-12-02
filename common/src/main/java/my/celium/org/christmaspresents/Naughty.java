package my.celium.org.christmaspresents;

import java.util.Locale;

/**
 * A prank picked in the wrapping menu. It stays a secret until the present is opened: clients only
 * learn it once opening starts. Nobody gets hurt and the gifts inside still come out.
 */
public enum Naughty {
    /** A normal present. */
    NICE,
    /** A lump of coal comes out with the gifts, in a puff of smoke. */
    COAL,
    /** A burst of snow in the opener's face: the frost creeps over the screen for a moment. */
    SNOWBALL,
    /** The wrapper's head springs out on a spring, laughing, and the opener jumps back. */
    JACK_IN_THE_BOX;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Naughty of(String id) {
        for (Naughty value : values()) {
            if (value.id().equals(id)) {
                return value;
            }
        }
        return NICE;
    }
}
