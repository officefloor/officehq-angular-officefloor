package net.officefloor.hq.app.rate;

import java.util.List;

/**
 * A grade's rate as the screen reads it: the percent with two decimals, e.g. "12.50", and its
 * from-date (yyyy-mm-dd), or null when it applies from the beginning of time, and its to-date (inclusive), or null when open-ended.
 * {@code level} is 0 for the sheet's own rate, 1 for its parent's, 2 for the parent's parent, 3 above that; above
 * {@link RateRepository#MAX_LEVEL}, those of the sheet it was cloned from (and so on up its source).
 * {@code version} is how many versions the rate has; its pct is always the newest one's.
 * {@code excluded} are the ids of the sheet's claims the newest version does not apply to (it was saved
 * forward-only after they were added); {@code older} are the older versions, newest first, a claim the
 * newest version does not apply to takes the first of which applies to it (none: the rate does not apply to it).
 */
public record RateResponse(String grade, String pct, String from, String to, int level, int version,
        List<Long> excluded, List<Older> older) {

    /** An older version of a rate: its percent, to-date and the claims it does not apply to. */
    public record Older(String pct, String to, List<Long> excluded) {
    }

    public RateResponse {
        excluded = excluded == null ? List.of() : List.copyOf(excluded);
        older = older == null ? List.of() : List.copyOf(older);
    }

    public RateResponse(String grade, String pct, String from, String to, int level, int version) {
        this(grade, pct, from, to, level, version, null, null);
    }

    public RateResponse(String grade, String pct, String from, String to, int version) {
        this(grade, pct, from, to, 0, version, null, null);
    }

    /** The same rate at another level. */
    public RateResponse atLevel(int at) {
        return new RateResponse(grade, pct, from, to, at, version, excluded, older);
    }

    /** The grade's rate in force on a date (yyyy-mm-dd), level by level: the sheet's own, else the
     * nearest ancestor's; null when none has one in force. */
    public static String rateAt(List<RateResponse> list, String grade, String date) {
        return rateAt(list, grade, date, null);
    }

    /**
     * The grade's rate that applies to a claim (by id; null: any claim, the rate in force) dated on a date
     * (yyyy-mm-dd), level by level: the sheet's own, else the nearest ancestor's; null when none applies.
     * A rate version saved forward-only after the claim was added does not apply to it.
     */
    public static String rateAt(List<RateResponse> list, String grade, String date, Long claimId) {
        java.util.SortedSet<Integer> levels = new java.util.TreeSet<>();
        for (RateResponse r : list) levels.add(r.level());
        for (int level : levels) {
            RateResponse best = null;
            String[] bestValue = null;
            for (RateResponse r : list) {
                if (r.level() != level || !r.grade().equals(grade)) continue;
                if (r.from() != null && (date == null || r.from().compareTo(date) > 0)) continue;
                String[] value = r.valueFor(claimId);
                if (value == null) continue;
                if (best == null || (best.from() == null ? "" : best.from()).compareTo(r.from() == null ? "" : r.from()) < 0) {
                    best = r;
                    bestValue = value;
                }
            }
            if (best != null && !(bestValue[1] != null && date != null && bestValue[1].compareTo(date) < 0)) return bestValue[0];
        }
        return null;
    }

    /** The pct and to-date of the version that applies to a claim (null: the newest); null when none does. */
    private String[] valueFor(Long claimId) {
        if (claimId == null || !excluded.contains(claimId)) return new String[] { pct, to };
        for (Older o : older)
            if (!o.excluded().contains(claimId)) return new String[] { o.pct(), o.to() };
        return null;
    }
}
