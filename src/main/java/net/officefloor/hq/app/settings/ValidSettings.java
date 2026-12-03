package net.officefloor.hq.app.settings;

import java.math.BigDecimal;

/**
 * A settings change that passed validation: who, whether the clerk limit changes and to what (null:
 * no limit), the new floor and the new terms (null: left as they are), and the terms per grade being
 * changed, by grade (an empty value: the grade uses the sheet's terms), and the from-date given for each
 * dated setting, by key, and the permission entries being changed, by action (blank: the standing rule).
 */
public record ValidSettings(String user, boolean clerkLimitChanged, BigDecimal clerkLimit, BigDecimal floor, Integer terms, BigDecimal latePct, boolean policyDateChanged, java.time.LocalDate policyDate,
        boolean periodNumberingFromChanged, java.time.LocalDate periodNumberingFrom,
        java.util.SortedMap<String, java.util.Optional<Integer>> gradeTerms,
        boolean capChanged, BigDecimal cap,
        boolean proofThresholdChanged, BigDecimal proofThreshold,
        boolean noteThresholdChanged, BigDecimal noteThreshold,
        java.util.Map<String, java.time.LocalDate> from,
        java.util.SortedMap<String, String> permissions,
        boolean graceDaysChanged, Integer graceDays,
        boolean entryDateChanged, java.time.LocalDate entryDate,
        java.util.SortedMap<String, java.util.Optional<Integer>> gradeGrace,
        java.util.SortedMap<String, java.util.Optional<BigDecimal>> gradeProofThreshold,
        boolean potChanged, BigDecimal pot,
        boolean alertThresholdChanged, BigDecimal alertThreshold,
        boolean parentChanged, String parent,
        Integer fiscalStartMonth,
        boolean roundingChanged, String rounding,
        boolean reviewThresholdChanged, BigDecimal reviewThreshold,
        boolean escalateAfterChanged, Integer escalateAfter,
        boolean reviewSlaChanged, Integer reviewSla,
        boolean proofKindsChanged, String proofKinds,
        boolean defaultGradeChanged, String defaultGrade,
        java.util.SortedMap<String, java.util.Optional<BigDecimal>> gradeClerkLimit,
        boolean scoreMidChanged, Integer scoreMid,
        boolean scoreHighChanged, Integer scoreHigh,
        boolean scoreLogChanged, boolean scoreLog,
        boolean maxOpenChanged, Integer maxOpen,
        boolean pendingSlaChanged, Integer pendingSla) {

    /** The from-date given for a dated setting; null when none was given (the sheet's today). */
    public java.time.LocalDate fromOf(String key) {
        return from == null ? null : from.get(key);
    }
}
