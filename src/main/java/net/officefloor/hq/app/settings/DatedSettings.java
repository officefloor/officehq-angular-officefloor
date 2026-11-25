package net.officefloor.hq.app.settings;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * A sheet's dated settings: for each key, the values recorded from their from-dates. The value in
 * force on a date is the one with the latest from-date on or before it; before every from-date the
 * key's starting value serves (floor 1.00, late percent 0.00, terms 14 days; none for the rest).
 */
public record DatedSettings(Map<String, List<DatedValue>> values) implements java.io.Serializable {

    public static final String FLOOR = "floor";
    public static final String LATE_PCT = "late-pct";
    public static final String TERMS = "terms";
    public static final String CLERK_LIMIT = "clerk-limit";
    public static final String CAP = "cap";
    public static final String GRACE = "grace";
    public static final String PROOF_THRESHOLD = "proof-threshold";
    public static final String NOTE_THRESHOLD = "note-threshold";
    public static final String REVIEW_THRESHOLD = "review-threshold";

    public static final String ROUNDING = "rounding";
    /** The rounding modes, by the code they are stored as. */
    public static final String HALF_UP = "half-up";
    public static final String HALF_EVEN = "half-even";
    public static final java.util.List<String> ROUNDING_MODES = java.util.List.of(HALF_UP, HALF_EVEN);

    /** A rounding mode's stored code (1 half-up, 2 half-even); null for none or an unknown mode. */
    public static Long roundingCode(String mode) {
        int i = ROUNDING_MODES.indexOf(mode);
        return i < 0 ? null : (long) (i + 1);
    }

    /** The rounding mode a stored code stands for; null for none. */
    public static String roundingMode(Long code) {
        return code == null || code < 1 || code > ROUNDING_MODES.size() ? null : ROUNDING_MODES.get(code.intValue() - 1);
    }

    public static final long START_FLOOR = 100;
    public static final long START_LATE_BP = 0;
    public static final int START_TERMS = 14;

    /** A value recorded from a date: its from-date (yyyy-mm-dd) and amount (null: none). */
    public record DatedValue(String from, Long amount) implements java.io.Serializable {
    }

    /** The recorded value of the key in force on the date, or null when none is recorded on or before it. */
    private DatedValue on(String key, String date) {
        DatedValue best = null;
        for (DatedValue v : values.getOrDefault(key, List.of()))
            if (v.from().compareTo(date) <= 0 && (best == null || best.from().compareTo(v.from()) < 0)) best = v;
        return best;
    }

    private Long amountOn(String key, String date) {
        DatedValue v = date == null ? null : on(key, date);
        return v == null ? null : v.amount();
    }

    /** The floor in cents in force on the date (yyyy-mm-dd). */
    public long floorOn(String date) {
        Long v = amountOn(FLOOR, date);
        return v == null ? START_FLOOR : v;
    }

    /** The late percent in hundredths of a percent in force on the date. */
    public long latePctOn(String date) {
        Long v = amountOn(LATE_PCT, date);
        return v == null ? START_LATE_BP : v;
    }

    /** The sheet's terms in days in force on the date. */
    public int termsOn(String date) {
        Long v = amountOn(TERMS, date);
        return v == null ? START_TERMS : v.intValue();
    }

    /** A grade's own terms in days in force on the date; null when it uses the sheet's terms. */
    public Integer gradeTermsOn(String grade, String date) {
        Long v = amountOn(TERMS + "-" + grade, date);
        return v == null ? null : v.intValue();
    }

    /** The terms in days for a grade on the date: its own when in force, else the sheet's. */
    public int termsFor(String grade, String date) {
        Integer own = gradeTermsOn(grade, date);
        return own != null ? own : termsOn(date);
    }

    /** A grade's grace in days in force on the date; null when it has none. */
    public Integer gradeGraceOn(String grade, String date) {
        if (grade == null) return null;
        Long v = amountOn(GRACE + "-" + grade, date);
        return v == null ? null : v.intValue();
    }

    /** The clerk limit in cents in force on the date; null for none. */
    public Long clerkLimitOn(LocalDate date) {
        return amountOn(CLERK_LIMIT, date == null ? null : date.toString());
    }

    /** The clerk limit in cents for a grade on the date: the grade's own when in force, else the sheet's. */
    public Long clerkLimitFor(String grade, LocalDate date) {
        Long own = grade == null ? null : amountOn(CLERK_LIMIT + "-" + grade, date == null ? null : date.toString());
        return own != null ? own : clerkLimitOn(date);
    }

    /** The proof threshold in cents in force on the date; null for none. */
    public Long proofThresholdOn(LocalDate date) {
        return amountOn(PROOF_THRESHOLD, date == null ? null : date.toString());
    }

    /** A grade's own proof threshold in cents in force on the date; null when it has none. */
    public Long gradeProofThresholdOn(String grade, LocalDate date) {
        if (grade == null) return null;
        return amountOn(PROOF_THRESHOLD + "-" + grade, date == null ? null : date.toString());
    }

    /** The proof threshold in cents for a grade on the date: its own when in force, else the sheet's. */
    public Long proofThresholdFor(String grade, LocalDate date) {
        Long own = gradeProofThresholdOn(grade, date);
        return own != null ? own : proofThresholdOn(date);
    }

    /** The note threshold in cents in force on the date; null for none. */
    public Long noteThresholdOn(LocalDate date) {
        return amountOn(NOTE_THRESHOLD, date == null ? null : date.toString());
    }

    /** The review threshold in cents in force on the date; null for none. */
    public Long reviewThresholdOn(LocalDate date) {
        return amountOn(REVIEW_THRESHOLD, date == null ? null : date.toString());
    }

    /** The rounding mode (half-up or half-even) in force on the date (yyyy-mm-dd); null for none. */
    public String roundingOn(String date) {
        return roundingMode(amountOn(ROUNDING, date));
    }

    /** The cap in cents in force on the date; null for none. */
    public Long capOn(LocalDate date) {
        return amountOn(CAP, date == null ? null : date.toString());
    }
}
