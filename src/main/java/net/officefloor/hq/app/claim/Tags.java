package net.officefloor.hq.app.claim;

import java.util.Locale;
import java.util.TreeSet;

/** A claim's tags: typed comma separated; each trimmed and lower-cased, blanks and repeats dropped, kept sorted. */
public final class Tags {
    private Tags() {
    }

    /** The tags as stored: sorted and comma separated; null when there are none. */
    public static String normalise(String typed) {
        if (typed == null) return null;
        TreeSet<String> tags = new TreeSet<>();
        for (String t : typed.split(",")) {
            String tag = t.strip().toLowerCase(Locale.ROOT);
            if (!tag.isEmpty()) tags.add(tag);
        }
        return tags.isEmpty() ? null : String.join(",", tags);
    }
}
