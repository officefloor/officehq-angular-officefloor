package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.util.Collection;

/** One of a person's dated own terms in days (null: none of their own), in force from its from-date until the next one. */
public record TermsFrom(Integer days, LocalDate from) implements java.io.Serializable {

    /** The dated terms in force on a date: the one with the latest from-date on or before it; null when none applies. */
    public static TermsFrom inForce(Collection<TermsFrom> dated, LocalDate date) {
        if (dated == null || date == null) return null;
        TermsFrom best = null;
        for (TermsFrom t : dated) {
            if (t.from().isAfter(date)) continue;
            if (best == null || t.from().isAfter(best.from())) best = t;
        }
        return best;
    }
}
