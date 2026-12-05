package net.officefloor.hq.app.rate;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Optional;

/**
 * A grade's rate on a sheet: a percent with two decimals, kept in hundredths of a percent, in force from
 * its from-date (null: from the beginning of time) through its to-date (null: with no end). It is the newest
 * of the grade and from-date's versions, numbered from 1 (0 when read from a snapshot taken before versions).
 */
public record Rate(String sheetId, String grade, long basisPoints, LocalDate from, LocalDate to, int version)
        implements java.io.Serializable {

    /** A rate as its first version. */
    public Rate(String sheetId, String grade, long basisPoints, LocalDate from, LocalDate to) {
        this(sheetId, grade, basisPoints, from, to, 1);
    }

    /** The percent with two decimals, e.g. "12.50". */
    public String pct() {
        return (basisPoints / 100) + "." + String.format("%02d", basisPoints % 100);
    }

    /** Whether this rate has started on the date. */
    public boolean startedBy(LocalDate date) {
        return from == null || !from.isAfter(date);
    }

    /** Whether this rate has ended before the date (the date is after its to-date). */
    public boolean endedBefore(LocalDate date) {
        return to != null && to.isBefore(date);
    }

    /**
     * The grade's rate in force on a date: the one with the latest from-date on or before it, unless that
     * one ended before the date; none when none applies. When the rates are a RateChain and none of the sheet's
     * own applies, the nearest parent sheet's rate for the grade and date is used.
     */
    public static Optional<Rate> inForce(Collection<Rate> rates, String grade, LocalDate date) {
        Optional<Rate> own = ownInForce(rates, grade, date);
        if (own.isPresent() || !(rates instanceof RateChain chain)) return own;
        for (Collection<Rate> level : chain.inherited()) {
            Optional<Rate> up = ownInForce(level, grade, date);
            if (up.isPresent()) return up;
        }
        return Optional.empty();
    }

    /** The grade's rate in force on a date among these rates only, never falling back to a parent sheet's. */
    private static Optional<Rate> ownInForce(Collection<Rate> rates, String grade, LocalDate date) {
        Rate best = null;
        for (Rate r : rates) {
            if (!r.grade().equals(grade) || !r.startedBy(date)) continue;
            if (best == null || (best.from() != null && r.from() != null && r.from().isAfter(best.from()))
                    || (best.from() == null && r.from() != null)) {
                best = r;
            }
        }
        if (best != null && best.endedBefore(date)) best = null;
        return Optional.ofNullable(best);
    }
}
