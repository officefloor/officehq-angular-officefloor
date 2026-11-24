package net.officefloor.hq.app.setting;

import java.math.BigDecimal;

/** Validated settings: whether the clerk limit is saved and its value with two decimals (null: no
 *  limit); the floor with two decimals, or null when it is kept; the terms in days, or null when
 *  they are kept; the late percent with two decimals, or null when it is kept; whether the policy
 *  date is saved and its value (null: blank, the sheet's today); gradeTerms: each grade whose own
 *  terms are saved, with its days (null: none, the sheet's terms), in grade order; whether the cap is saved and its value with two decimals (null: no cap);
 *  from: the from-date given for each dated setting saved, by its key (absent: the sheet's today);
 *  whether the proof threshold is saved and its value with two decimals (null: none);
 *  perms: each permission matrix entry saved, by action in matrix order, its roles comma separated
 *  ("": blank, the standing rule); whether the grace days are saved and their value (null: off); whether the note threshold is saved and its value with two decimals (null: none);
 *  gradeGrace: each grade whose grace days are saved, with its days (empty: none), in grade order;
 *  gradeProof: each grade whose own proof threshold is saved, with its value (empty: none), in grade order;
 *  whether the pot is saved and its value with two decimals (null: none);
 *  whether the parent sheet is saved and its id, trimmed (null: none);
 *  the fiscal year start month, 1 to 12 (null: not saved);
 *  whether the alert threshold is saved and its value with two decimals (null: off);
 *  whether the rounding mode is saved and its value, half-up or half-even (null: none);
 *  whether the review threshold is saved and its value with two decimals (null: none);
 *  whether the escalation gap is saved and its days (null: off);
 *  whether the review SLA is saved and its days (null: none);
 *  whether the proof kinds are saved and their list, comma separated (null: none);
 *  whether the default grade is saved and its value (null: blank, A);
 *  gradeClerkLimit: each grade whose own clerk limit is saved, with its value (empty: none), in grade order;
 *  whether each score threshold is saved and its value (null: blank);
 *  whether the score log switch is saved and whether it is on;
 *  whether the maximum of open claims per person is saved and its value (null: none);
 *  whether the pending SLA is saved and its days (null: none). */
public record SettingsInput(boolean clerkLimitGiven, BigDecimal clerkLimit, BigDecimal floor, Integer terms, BigDecimal latePct,
        boolean policyDateGiven, java.time.LocalDate policyDate,
        boolean periodNumberingFromGiven, java.time.LocalDate periodNumberingFrom,
        java.util.SortedMap<String, java.util.Optional<Integer>> gradeTerms,
        boolean capGiven, BigDecimal cap, java.util.Map<String, java.time.LocalDate> from,
        boolean proofThresholdGiven, BigDecimal proofThreshold, java.util.Map<String, String> perms,
        boolean graceDaysGiven, Integer graceDays,
        boolean noteThresholdGiven, BigDecimal noteThreshold,
        boolean entryDateGiven, java.time.LocalDate entryDate,
        java.util.SortedMap<String, java.util.Optional<Integer>> gradeGrace,
        java.util.SortedMap<String, java.util.Optional<BigDecimal>> gradeProof,
        boolean potGiven, BigDecimal pot, boolean parentGiven, String parent, Integer fiscalStartMonth,
        boolean alertThresholdGiven, BigDecimal alertThreshold,
        boolean roundingGiven, String rounding,
        boolean reviewThresholdGiven, BigDecimal reviewThreshold,
        boolean escalateAfterGiven, Integer escalateAfter,
        boolean reviewSlaGiven, Integer reviewSla,
        boolean proofKindsGiven, String proofKinds,
        boolean defaultGradeGiven, String defaultGrade,
        java.util.SortedMap<String, java.util.Optional<BigDecimal>> gradeClerkLimit,
        boolean scoreMidGiven, Integer scoreMid, boolean scoreHighGiven, Integer scoreHigh,
        boolean scoreLogGiven, boolean scoreLog,
        boolean maxOpenGiven, Integer maxOpen,
        boolean pendingSlaGiven, Integer pendingSla) {

    /** The from-date given for {@code key}, or null when none was (the sheet's today). */
    public java.time.LocalDate fromOf(String key) {
        return from.get(key);
    }
}
