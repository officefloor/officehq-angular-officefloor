package net.officefloor.hq.app.rate;

/**
 * A grade's rate as the screen reads it: the percent with two decimals, e.g. "12.50", and its
 * from-date (yyyy-mm-dd), or null when it applies from the beginning of time, and its to-date (inclusive), or null when open-ended.
 * {@code level} is 0 for the sheet's own rate, 1 for its parent's, 2 for the parent's parent, 3 above that.
 * {@code version} is how many versions the rate has; its pct is always the newest one's.
 */
public record RateResponse(String grade, String pct, String from, String to, int level, int version) {
    public RateResponse(String grade, String pct, String from, String to, int version) {
        this(grade, pct, from, to, 0, version);
    }

    /** The grade's rate in force on a date (yyyy-mm-dd), level by level: the sheet's own, else the
     * nearest ancestor's; null when none has one in force. */
    public static String rateAt(java.util.List<RateResponse> list, String grade, String date) {
        for (int level = 0; level <= RateRepository.MAX_LEVEL; level++) {
            RateResponse best = null;
            for (RateResponse r : list) {
                if (r.level() != level || !r.grade().equals(grade)) continue;
                if (r.from() != null && (date == null || r.from().compareTo(date) > 0)) continue;
                if (best == null || (best.from() == null ? "" : best.from()).compareTo(r.from() == null ? "" : r.from()) < 0)
                    best = r;
            }
            if (best != null && !(best.to() != null && date != null && best.to().compareTo(date) < 0)) return best.pct();
        }
        return null;
    }
}
