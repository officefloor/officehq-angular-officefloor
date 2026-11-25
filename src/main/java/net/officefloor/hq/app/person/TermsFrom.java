package net.officefloor.hq.app.person;

import java.util.List;

/** One record of a person's own terms: the terms in days (null for none, so their grade's or the
 *  sheet's serve) and the date they apply from (yyyy-mm-dd; null for the terms from the beginning
 *  of time). */
public record TermsFrom(Integer terms, String from) implements java.io.Serializable {

    /** The person's own terms in force on {@code date} (yyyy-mm-dd): the record with the latest
     *  from-date on or before it, else the one from the beginning of time; null when none. */
    public static Integer on(List<TermsFrom> terms, String date) {
        TermsFrom best = null;
        for (TermsFrom t : terms) {
            if (t.from() != null && (date == null || t.from().compareTo(date) > 0)) continue;
            if (best == null || (best.from() == null ? "" : best.from()).compareTo(t.from() == null ? "" : t.from()) < 0)
                best = t;
        }
        return best == null ? null : best.terms();
    }

    /** The terms from the beginning of time; null when none. */
    public static Integer base(List<TermsFrom> terms) {
        for (TermsFrom t : terms) if (t.from() == null) return t.terms();
        return null;
    }
}
