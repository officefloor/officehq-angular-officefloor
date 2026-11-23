package net.officefloor.hq.app.claim;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** A claim's tags: given as comma separated text, each trimmed and lower-cased, blanks and repeats
 *  dropped; held sorted and comma separated (no spaces). */
public final class ClaimTags {

    private ClaimTags() {
    }

    /** The tags of {@code text} sorted and comma separated; null when there are none. */
    public static String normalise(String text) {
        if (text == null) {
            return null;
        }
        String tags = Arrays.stream(text.split(",")).map(t -> t.trim().toLowerCase(Locale.ROOT))
                .filter(t -> !t.isEmpty()).distinct().sorted().collect(Collectors.joining(","));
        return tags.isEmpty() ? null : tags;
    }

    /** The tags held in {@code tags} (as {@link #normalise} gives them; null: none). */
    public static List<String> list(String tags) {
        return tags == null || tags.isEmpty() ? List.of() : List.of(tags.split(","));
    }

    /** The tags held in {@code tags} as the screen shows them: comma and space separated ("" when none). */
    public static String shown(String tags) {
        return String.join(", ", list(tags));
    }
}
