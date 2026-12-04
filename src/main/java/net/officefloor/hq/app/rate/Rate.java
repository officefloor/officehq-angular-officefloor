package net.officefloor.hq.app.rate;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Optional;

/**
 * A grade's rate on a sheet: a percent with two decimals, kept in hundredths of a percent, in force from
 * its from-date (null: from the beginning of time).
 */
public record Rate(String sheetId, String grade, long basisPoints, LocalDate from) {

    /** The percent with two decimals, e.g. "12.50". */
    public String pct() {
        return (basisPoints / 100) + "." + String.format("%02d", basisPoints % 100);
    }

    /** Whether this rate has started on the date. */
    public boolean startedBy(LocalDate date) {
        return from == null || !from.isAfter(date);
    }

    /** The grade's rate in force on a date: the one with the latest from-date on or before it; none when none applies. */
    public static Optional<Rate> inForce(Collection<Rate> rates, String grade, LocalDate date) {
        Rate best = null;
        for (Rate r : rates) {
            if (!r.grade().equals(grade) || !r.startedBy(date)) continue;
            if (best == null || (best.from() != null && r.from() != null && r.from().isAfter(best.from()))
                    || (best.from() == null && r.from() != null)) {
                best = r;
            }
        }
        return Optional.ofNullable(best);
    }
}
