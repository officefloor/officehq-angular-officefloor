package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * The dated settings of a sheet: for each key (floor, late-pct, terms, terms-&lt;grade&gt;, clerk-limit, cap, proof-threshold, note-threshold, review-threshold) its values
 * by from-date. The value in force on a date is the one with the latest from-date on or before it; before every
 * from-date the starting value applies (floor 1.00, late-pct 0.00, terms 14; none for the others).
 */
public final class DatedSettings {
    public static final BigDecimal DEFAULT_FLOOR = new BigDecimal("1.00");
    public static final BigDecimal DEFAULT_LATE_PCT = new BigDecimal("0.00");
    public static final int DEFAULT_TERMS = 14;

    /** A recorded value; {@code value} null records "none". */
    private record Entry(BigDecimal value) {
    }

    private final Map<String, TreeMap<LocalDate, Entry>> byKey = new HashMap<>();

    void put(String key, LocalDate from, BigDecimal value) {
        byKey.computeIfAbsent(key, k -> new TreeMap<>()).put(from, new Entry(value == null ? null : value.setScale(2)));
    }

    /** The value of a key in force on a date, or null when none is (nothing recorded, or "none" recorded). */
    public BigDecimal on(String key, LocalDate date) {
        TreeMap<LocalDate, Entry> values = byKey.get(key);
        if (values == null) {
            return null;
        }
        Map.Entry<LocalDate, Entry> e = values.floorEntry(date);
        return e == null ? null : e.getValue().value();
    }

    public BigDecimal floor(LocalDate date) {
        BigDecimal v = on(ValidateSetting.FLOOR, date);
        return v == null ? DEFAULT_FLOOR : v;
    }

    public BigDecimal latePct(LocalDate date) {
        BigDecimal v = on(ValidateSetting.LATE_PCT, date);
        return v == null ? DEFAULT_LATE_PCT : v;
    }

    public int terms(LocalDate date) {
        BigDecimal v = on(ValidateSetting.TERMS, date);
        return v == null ? DEFAULT_TERMS : v.intValue();
    }

    /** A grade's own terms in force on a date, or null when it has none then (it uses the sheet's terms). */
    public Integer gradeTerms(String grade, LocalDate date) {
        BigDecimal v = grade == null ? null : on(GradeTerms.PREFIX + grade, date);
        return v == null ? null : v.intValue();
    }

    /** The terms in force for a grade on a date: its own, else the sheet's. */
    public int termsFor(String grade, LocalDate date) {
        Integer own = gradeTerms(grade, date);
        return own != null ? own : terms(date);
    }

    /** The grades' own terms in force on a date, by grade (a grade without its own is left out). */
    public Map<String, Integer> gradeTerms(LocalDate date) {
        Map<String, Integer> out = new TreeMap<>();
        for (String key : new TreeSet<>(byKey.keySet())) {
            String grade = GradeTerms.gradeOf(key);
            if (grade != null) {
                Integer t = gradeTerms(grade, date);
                if (t != null) {
                    out.put(grade, t);
                }
            }
        }
        return out;
    }

    /** A grade's grace days in force on a date: 0 when it has none then. */
    public int graceFor(String grade, LocalDate date) {
        BigDecimal v = grade == null ? null : on(GradeGrace.PREFIX + grade, date);
        return v == null ? 0 : v.intValue();
    }

    /** The grades' grace days in force on a date, by grade (a grade without one is left out). */
    public Map<String, Integer> gradeGrace(LocalDate date) {
        Map<String, Integer> out = new TreeMap<>();
        for (String key : new TreeSet<>(byKey.keySet())) {
            String grade = GradeGrace.gradeOf(key);
            if (grade != null) {
                BigDecimal v = on(key, date);
                if (v != null) {
                    out.put(grade, v.intValue());
                }
            }
        }
        return out;
    }

    public BigDecimal clerkLimit(LocalDate date) {
        return on(ValidateSetting.CLERK_LIMIT, date);
    }

    /** The clerk limit in force on a date for a claim whose person has {@code grade}: the grade's own when set then,
     *  else the sheet's (null for none). */
    public BigDecimal clerkLimitFor(String grade, LocalDate date) {
        BigDecimal own = grade == null ? null : on(GradeClerkLimit.PREFIX + grade, date);
        return own != null ? own : clerkLimit(date);
    }

    /** The grades' own clerk limits in force on a date, by grade (a grade without one is left out). */
    public Map<String, String> gradeClerkLimit(LocalDate date) {
        Map<String, String> out = new TreeMap<>();
        for (String key : new TreeSet<>(byKey.keySet())) {
            String grade = GradeClerkLimit.gradeOf(key);
            if (grade != null) {
                BigDecimal v = on(key, date);
                if (v != null) {
                    out.put(grade, v.toPlainString());
                }
            }
        }
        return out;
    }

    public BigDecimal cap(LocalDate date) {
        return on(ValidateSetting.CAP, date);
    }

    /** The proof threshold in force on a date, or null for none. */
    public BigDecimal proofThreshold(LocalDate date) {
        return on(ValidateSetting.PROOF_THRESHOLD, date);
    }

    /** The proof threshold in force for a claim of a grade dated {@code date}: the grade's own when set then, else
     *  the sheet's (null for none). */
    public BigDecimal proofThresholdFor(String grade, LocalDate date) {
        BigDecimal own = grade == null ? null : on(GradeProofThreshold.PREFIX + grade, date);
        return own != null ? own : proofThreshold(date);
    }

    /** The grades' own proof thresholds in force on a date, by grade (a grade without one is left out). */
    public Map<String, String> gradeProofThreshold(LocalDate date) {
        Map<String, String> out = new TreeMap<>();
        for (String key : new TreeSet<>(byKey.keySet())) {
            String grade = GradeProofThreshold.gradeOf(key);
            if (grade != null) {
                BigDecimal v = on(key, date);
                if (v != null) {
                    out.put(grade, v.toPlainString());
                }
            }
        }
        return out;
    }

    /** The rounding mode in force on a date, or null for none (the policy date decides). */
    public java.math.RoundingMode rounding(LocalDate date) {
        return RoundingSetting.mode(on(ValidateSetting.ROUNDING, date));
    }

    /** The rounding mode in force on a date as shown (half-up or half-even), blank for none. */
    public String roundingText(LocalDate date) {
        return RoundingSetting.text(on(ValidateSetting.ROUNDING, date));
    }

    /** The note threshold in force on a date, or null for none. */
    public BigDecimal noteThreshold(LocalDate date) {
        return on(ValidateSetting.NOTE_THRESHOLD, date);
    }

    /** The review threshold in force on a date, or null for none: a claim opened with a due above it goes to REVIEW. */
    public BigDecimal reviewThreshold(LocalDate date) {
        return on(ValidateSetting.REVIEW_THRESHOLD, date);
    }
}
