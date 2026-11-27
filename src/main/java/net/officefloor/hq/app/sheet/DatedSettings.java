package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * A sheet's dated settings: each key's values by from-date. The value in force on a date is the one with the
 * latest from-date on or before it; before every from-date the floor, late percent and terms take the sheet's
 * starting value (1.00, 0.00, 14 days) and the other keys none.
 */
final class DatedSettings {

    static final BigDecimal START_FLOOR = new BigDecimal("1.00");
    static final BigDecimal START_LATE_PCT = new BigDecimal("0.00");
    static final int START_TERMS = 14;

    private final Map<String, NavigableMap<LocalDate, String>> values = new HashMap<>();

    void put(String key, LocalDate from, String value) {
        values.computeIfAbsent(key, k -> new TreeMap<>()).put(from, value);
    }

    /** The value recorded for a key in force on a date; null when none (or none recorded on or before it). */
    String on(String key, LocalDate date) {
        NavigableMap<LocalDate, String> m = values.get(key);
        if (m == null) {
            return null;
        }
        Map.Entry<LocalDate, String> e = m.floorEntry(date);
        return e == null ? null : e.getValue();
    }

    BigDecimal floorOn(LocalDate date) {
        String v = on("floor", date);
        return (v == null ? START_FLOOR : new BigDecimal(v)).setScale(2);
    }

    BigDecimal latePctOn(LocalDate date) {
        String v = on("late-pct", date);
        return (v == null ? START_LATE_PCT : new BigDecimal(v)).setScale(2);
    }

    int termsOn(LocalDate date) {
        String v = on("terms", date);
        return v == null ? START_TERMS : Integer.parseInt(v);
    }

    /** A grade's own terms in force on a date; null when none (the grade uses the sheet's terms). */
    Integer gradeTermsOn(String grade, LocalDate date) {
        if (grade == null) {
            return null;
        }
        String v = on("terms-" + grade, date);
        return v == null ? null : Integer.parseInt(v);
    }

    /** The terms in force for a grade on a date: its own, else the sheet's. */
    int termsFor(String grade, LocalDate date) {
        Integer own = gradeTermsOn(grade, date);
        return own != null ? own : termsOn(date);
    }

    /** A grade's grace days in force on a date; 0 when none (blank or never set). */
    int graceFor(String grade, LocalDate date) {
        if (grade == null) {
            return 0;
        }
        String v = on("grace-" + grade, date);
        return v == null ? 0 : Integer.parseInt(v);
    }

    /** A grade's own grace days in force on a date; null when none. */
    Integer gradeGraceOn(String grade, LocalDate date) {
        String v = grade == null ? null : on("grace-" + grade, date);
        return v == null ? null : Integer.parseInt(v);
    }

    /** A grade's own proof threshold in force on a date, two decimals; null when none (blank or never set). */
    BigDecimal gradeProofThresholdOn(String grade, LocalDate date) {
        return grade == null ? null : amountOn("proof-threshold-" + grade, date);
    }

    /** The proof threshold in force for a grade on a date: its own when set, else the sheet's; null when none. */
    BigDecimal proofThresholdFor(String grade, LocalDate date) {
        BigDecimal own = gradeProofThresholdOn(grade, date);
        return own != null ? own : amountOn("proof-threshold", date);
    }

    /** The rounding mode in force on a date; null when none (blank or never set). */
    java.math.RoundingMode roundingOn(LocalDate date) {
        String v = on("rounding", date);
        if ("half-up".equals(v)) {
            return java.math.RoundingMode.HALF_UP;
        }
        if ("half-even".equals(v)) {
            return java.math.RoundingMode.HALF_EVEN;
        }
        return null;
    }

    /** The rounding mode as text in force on a date; null when none. */
    String roundingTextOn(LocalDate date) {
        return roundingOn(date) == null ? null : on("rounding", date);
    }

    BigDecimal amountOn(String key, LocalDate date) {
        String v = on(key, date);
        return v == null ? null : new BigDecimal(v).setScale(2);
    }
}
