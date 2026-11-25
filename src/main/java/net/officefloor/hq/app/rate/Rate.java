package net.officefloor.hq.app.rate;

import java.util.List;

/** A grade's rate on a sheet, as the screen shows it: the grade, the percent (two decimals) and the
 *  date it applies from (yyyy-mm-dd; null when it applies from the beginning of time)
 *  and the date it applies through (null when it is open-ended), and how many versions it has
 *  (the one in force being the newest), and, when it is forward-only (saved with a from-date on or
 *  after the sheet's today), the highest claim id there was when it was saved: it then applies only
 *  to claims added after that (null: it applies to every claim), and the older versions a claim it
 *  does not apply to goes by instead, newest first (down to the newest one that applies to every
 *  claim; empty when it applies to every claim). */
public record Rate(String grade, String rate, String from, String to, int version, Long after, List<Rate> earlier)
        implements java.io.Serializable {

    public Rate {
        earlier = earlier == null ? List.of() : List.copyOf(earlier);
    }

    /** Hundredths of a percent as a percent with two decimals. */
    static String percent(long bp) {
        return String.format("%d.%02d", bp / 100, bp % 100);
    }

    /** True when this version applies to a claim added as {@code added} (see {@link #after}). */
    boolean appliesTo(long added) {
        return after == null || added > after;
    }

    /** The version of this rate a claim added as {@code added} goes by: the newest that applies to it;
     *  null when none does. */
    Rate forClaim(long added) {
        if (appliesTo(added)) return this;
        for (Rate r : earlier) if (r.appliesTo(added)) return r;
        return null;
    }
}
