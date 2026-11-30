package net.officefloor.hq.app.claim;

import java.util.Arrays;
import java.util.Locale;
import java.util.TreeSet;

/** A claim's tags: comma separated, each trimmed and lower-cased, repeats dropped, kept sorted as "a,b". */
public final class ClaimTags {
    private ClaimTags() {
    }

    static final int TAGS_MAX = 2000;

    /** The tags as given, normalised: "a,b"; null when none. Refused when too long. */
    public static String tags(String text) throws InvalidClaimException {
        if (text == null) {
            return null;
        }
        TreeSet<String> set = new TreeSet<>();
        for (String t : text.split(",")) {
            String tag = t.trim().toLowerCase(Locale.ROOT);
            if (!tag.isEmpty()) {
                set.add(tag);
            }
        }
        if (set.isEmpty()) {
            return null;
        }
        String joined = String.join(",", set);
        if (joined.length() > TAGS_MAX) {
            throw new InvalidClaimException("The tags are too long.");
        }
        return joined;
    }

    /** The separate tags of a stored tags text (none for null). */
    public static java.util.List<String> split(String tags) {
        return tags == null || tags.isEmpty() ? java.util.List.of() : Arrays.asList(tags.split(","));
    }
}
