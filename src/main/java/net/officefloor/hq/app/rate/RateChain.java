package net.officefloor.hq.app.rate;

import java.util.List;

/** The rates a sheet's figures go by: its own rates first, then those of its parent sheet, its
 *  parent's parent and so on (at most {@link #MAX_UP} levels up), then, for a cloned sheet, those of the
 *  sheet it was cloned from (and so on up that sheet's parents and source). A grade's rate on a date is
 *  the first level's that has one in force then. */
public record RateChain(List<List<Rate>> levels) implements java.io.Serializable {

    /** How many parent levels up a rate is looked for. */
    public static final int MAX_UP = 3;

    /** Only the sheet's own rates. */
    public static RateChain of(List<Rate> own) {
        return new RateChain(List.of(own));
    }

    /** The grade's rate on a date in hundredths of a percent, from the first level with one in force
     *  then; null when none has. */
    public Long bpOn(String grade, String date) {
        for (List<Rate> level : levels) {
            Long bp = bpOn(level, grade, date);
            if (bp != null) return bp;
        }
        return null;
    }

    /** The grade's rate on a claim's date for a claim added as {@code added}: as {@link #bpOn(String, String)}
     *  but each rate taken as the version that applies to the claim (a forward-only rate saved after
     *  the claim was added does not; see {@link Rate#forClaim}). */
    public Long bpFor(String grade, String date, long added) {
        for (List<Rate> level : levels) {
            List<Rate> applying = new java.util.ArrayList<>();
            for (Rate r : level) {
                Rate v = r.grade().equals(grade) ? r.forClaim(added) : null;
                if (v != null) applying.add(v);
            }
            Long bp = bpOn(applying, grade, date);
            if (bp != null) return bp;
        }
        return null;
    }

    /** The grade's rate on a date in one list: the latest from-date on or before it; null when there
     *  is none, or when the date is after that rate's to-date. */
    public static Long bpOn(List<Rate> rates, String grade, String date) {
        Rate best = null;
        for (Rate r : rates) {
            if (!r.grade().equals(grade) || (r.from() != null && r.from().compareTo(date) > 0)) continue;
            if (best == null || (best.from() == null ? "" : best.from()).compareTo(r.from() == null ? "" : r.from()) < 0)
                best = r;
        }
        if (best == null || (best.to() != null && best.to().compareTo(date) < 0)) return null;
        String[] parts = best.rate().split("\\.");
        String frac = ((parts.length > 1 ? parts[1] : "") + "00").substring(0, 2);
        return Long.parseLong(parts[0]) * 100 + Long.parseLong(frac);
    }
}
