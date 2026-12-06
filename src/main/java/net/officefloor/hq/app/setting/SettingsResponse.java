package net.officefloor.hq.app.setting;

import java.util.List;

/**
 * The sheet's settings as the screen shows them: the clerk limit ("" no limit), the roles assigned and the
 * floor (two decimals) and the terms in days (a claim's due-by is its date plus them) and the late percent
 * (two decimals) and the policy date (yyyy-mm-dd; "" when blank, the sheet's today), and the terms each grade
 * has of its own in days, by grade (a grade with none is left out: it uses the sheet's terms), and the cap
 * (two decimals; "" for none) — each of these figures the one in force on the sheet's today — and every value
 * recorded for each dated key (floor, late-pct, terms, terms-<grade>, clerk-limit, cap, proof-threshold, note-threshold), oldest from-date first,
 * and the proof threshold in force on the sheet's today (two decimals; "" for none), and the permission matrix as
 * set: by action, its roles comma separated (an action left blank, keeping the standing rule, is left out),
 * and the grace days ("" when off), and the delegations of the steward role, oldest first, and the note threshold
 * in force on the sheet's today (two decimals; "" for none), and the entry date (yyyy-mm-dd; "" when off), and the
 * grace days each grade has in force on the sheet's today, by grade (a grade with none is left out; grace-<grade> is
 * dated too), and the proof threshold each grade has of its own in force on the sheet's today, by grade (two
 * decimals; a grade with none is left out; proof-threshold-<grade> is dated too), and the pot (two decimals, not
 * dated; "" for none), and the parent sheet's id (not dated; "" for none), and the fiscal year start month (1 to 12, not dated), and the alert threshold (two decimals, not dated; "" when off), and the rounding mode in force on the sheet's today
 * (half-up or half-even; "" for none: a claim then rounds by the policy date; rounding is dated too), and the review
 * threshold in force on the sheet's today (two decimals; "" for none; review-threshold is dated too), and the escalation
 * gap in days (not dated; "" when off), and the review SLA in days (not dated; "" for none), and the proof kinds (not dated; comma separated; "" for none),
 * and the default grade (not dated; one of the sheet's grades; "" for none: a new person then takes A), and the clerk limit each
 * grade has of its own in force on the sheet's today, by grade (two decimals; a grade with none is left out;
 * clerk-limit-<grade> is dated too), and the mid and high score thresholds (whole numbers, not dated; "" when blank),
 * and the score log switch (not dated; "on", or "" when off), and the maximum of OPEN or PENDING claims a person
 * may have (a whole number, not dated; "" for none), and the pending SLA in days (not dated; "" for none), and the
 * from-date of each policy version (yyyy-mm-dd; "" for none), version 1 first: the current version is their count.
 */
public record SettingsResponse(String clerkLimit, List<RoleResponse> roles, String floor, String terms,
        String latePct, String policyDate, String periodNumberingFrom, java.util.Map<String, String> gradeTerms, String cap,
        java.util.Map<String, List<DatedValue>> dated, String proofThreshold,
        java.util.Map<String, String> permissions, String graceDays,
        List<DelegationResponse> delegations, String noteThreshold, String entryDate,
        java.util.Map<String, String> gradeGrace, java.util.Map<String, String> gradeProofThreshold, String pot, String parent,
        String fiscalStartMonth, String alertThreshold, String rounding, String reviewThreshold,
        String escalateAfter, String reviewSla, String proofKinds, String defaultGrade,
        java.util.Map<String, String> gradeClerkLimit, String scoreMid, String scoreHigh, String scoreLog,
        String maxOpen, String pendingSla, List<String> policyVersions) {

    /** These settings showing a parent sheet (null: none). */
    public SettingsResponse withParent(String parentId) {
        return new SettingsResponse(clerkLimit, roles, floor, terms, latePct, policyDate, periodNumberingFrom,
                gradeTerms, cap, dated, proofThreshold, permissions, graceDays, delegations, noteThreshold, entryDate,
                gradeGrace, gradeProofThreshold, pot, parentId == null ? "" : parentId, fiscalStartMonth, alertThreshold,
                rounding, reviewThreshold, escalateAfter, reviewSla, proofKinds, defaultGrade, gradeClerkLimit, scoreMid, scoreHigh, scoreLog, maxOpen, pendingSla, policyVersions);
    }

    /** These settings showing the sheet's proof kinds (not dated, so an as-of view shows the sheet's own). */
    public SettingsResponse withProofKinds(String kinds) {
        return new SettingsResponse(clerkLimit, roles, floor, terms, latePct, policyDate, periodNumberingFrom,
                gradeTerms, cap, dated, proofThreshold, permissions, graceDays, delegations, noteThreshold, entryDate,
                gradeGrace, gradeProofThreshold, pot, parent, fiscalStartMonth, alertThreshold, rounding, reviewThreshold,
                escalateAfter, reviewSla, kinds, defaultGrade, gradeClerkLimit, scoreMid, scoreHigh, scoreLog, maxOpen, pendingSla, policyVersions);
    }

    /** These settings showing a fiscal year start month (not dated, so an as-of view shows the sheet's own). */
    public SettingsResponse withFiscalStartMonth(int month) {
        return new SettingsResponse(clerkLimit, roles, floor, terms, latePct, policyDate, periodNumberingFrom,
                gradeTerms, cap, dated, proofThreshold, permissions, graceDays, delegations, noteThreshold, entryDate,
                gradeGrace, gradeProofThreshold, pot, parent, String.valueOf(month), alertThreshold, rounding, reviewThreshold,
                escalateAfter, reviewSla, proofKinds, defaultGrade, gradeClerkLimit, scoreMid, scoreHigh, scoreLog, maxOpen, pendingSla, policyVersions);
    }

    /** These settings showing the sheet's default grade (not dated, so an as-of view shows the sheet's own). */
    public SettingsResponse withDefaultGrade(String grade) {
        return new SettingsResponse(clerkLimit, roles, floor, terms, latePct, policyDate, periodNumberingFrom,
                gradeTerms, cap, dated, proofThreshold, permissions, graceDays, delegations, noteThreshold, entryDate,
                gradeGrace, gradeProofThreshold, pot, parent, fiscalStartMonth, alertThreshold, rounding, reviewThreshold,
                escalateAfter, reviewSla, proofKinds, grade, gradeClerkLimit, scoreMid, scoreHigh, scoreLog, maxOpen, pendingSla, policyVersions);
    }

    /** These settings showing the sheet's score thresholds (not dated, so an as-of view shows the sheet's own). */
    public SettingsResponse withScoreThresholds(Integer mid, Integer high) {
        return new SettingsResponse(clerkLimit, roles, floor, terms, latePct, policyDate, periodNumberingFrom,
                gradeTerms, cap, dated, proofThreshold, permissions, graceDays, delegations, noteThreshold, entryDate,
                gradeGrace, gradeProofThreshold, pot, parent, fiscalStartMonth, alertThreshold, rounding, reviewThreshold,
                escalateAfter, reviewSla, proofKinds, defaultGrade, gradeClerkLimit,
                mid == null ? "" : String.valueOf(mid), high == null ? "" : String.valueOf(high), scoreLog, maxOpen, pendingSla, policyVersions);
    }

    /** These settings showing the sheet's score log switch (not dated, so an as-of view shows the sheet's own). */
    public SettingsResponse withScoreLog(boolean on) {
        return new SettingsResponse(clerkLimit, roles, floor, terms, latePct, policyDate, periodNumberingFrom,
                gradeTerms, cap, dated, proofThreshold, permissions, graceDays, delegations, noteThreshold, entryDate,
                gradeGrace, gradeProofThreshold, pot, parent, fiscalStartMonth, alertThreshold, rounding, reviewThreshold,
                escalateAfter, reviewSla, proofKinds, defaultGrade, gradeClerkLimit, scoreMid, scoreHigh, on ? "on" : "", maxOpen, pendingSla, policyVersions);
    }

    /** These settings showing the sheet's maximum of open claims per person (not dated, so an as-of view shows the sheet's own). */
    public SettingsResponse withMaxOpen(Integer max) {
        return new SettingsResponse(clerkLimit, roles, floor, terms, latePct, policyDate, periodNumberingFrom,
                gradeTerms, cap, dated, proofThreshold, permissions, graceDays, delegations, noteThreshold, entryDate,
                gradeGrace, gradeProofThreshold, pot, parent, fiscalStartMonth, alertThreshold, rounding, reviewThreshold,
                escalateAfter, reviewSla, proofKinds, defaultGrade, gradeClerkLimit, scoreMid, scoreHigh, scoreLog,
                max == null ? "" : String.valueOf(max), pendingSla, policyVersions);
    }

    /** A value recorded for a dated key: in force from its from-date (yyyy-mm-dd); its value as shown ("" for none). */
    public record DatedValue(String from, String value) {
    }

    public static SettingsResponse of(String sheetId, SettingsRepository repository) {
        return new SettingsResponse(SettingsRepository.money(repository.clerkLimit(sheetId)),
                repository.roles(sheetId), SettingsRepository.money(repository.floor(sheetId)),
                String.valueOf(repository.terms(sheetId)), SettingsRepository.money(repository.latePct(sheetId)),
                policyDateText(repository.policyDateSet(sheetId)),
                policyDateText(repository.periodNumberingFrom(sheetId)), gradeTerms(sheetId, repository),
                SettingsRepository.money(repository.cap(sheetId)), dated(sheetId, repository),
                SettingsRepository.money(repository.proofThreshold(sheetId)), repository.permissions(sheetId),
                repository.graceDays(sheetId) == null ? "" : String.valueOf(repository.graceDays(sheetId)),
                repository.delegations(sheetId), SettingsRepository.money(repository.noteThreshold(sheetId)),
                policyDateText(repository.entryDate(sheetId)), gradeGrace(sheetId, repository),
                gradeProofThreshold(sheetId, repository), SettingsRepository.money(repository.pot(sheetId)), "",
                String.valueOf(repository.fiscalStartMonth(sheetId)),
                SettingsRepository.money(repository.alertThreshold(sheetId)),
                SettingsRepository.roundingText(repository.rounding(sheetId)),
                SettingsRepository.money(repository.reviewThreshold(sheetId)),
                repository.escalateAfter(sheetId) == null ? "" : String.valueOf(repository.escalateAfter(sheetId)),
                repository.reviewSla(sheetId) == null ? "" : String.valueOf(repository.reviewSla(sheetId)),
                String.join(",", repository.proofKinds(sheetId)), repository.defaultGrade(sheetId),
                gradeClerkLimit(sheetId, repository),
                repository.scoreMid(sheetId) == null ? "" : String.valueOf(repository.scoreMid(sheetId)),
                repository.scoreHigh(sheetId) == null ? "" : String.valueOf(repository.scoreHigh(sheetId)),
                repository.scoreLog(sheetId) ? "on" : "",
                repository.maxOpen(sheetId) == null ? "" : String.valueOf(repository.maxOpen(sheetId)),
                repository.pendingSla(sheetId) == null ? "" : String.valueOf(repository.pendingSla(sheetId)),
                repository.policyVersions(sheetId));
    }

    /**
     * The sheet's settings as they stood at the end of a date (see SheetHistory.asOf), each figure the one in
     * force on that date.
     */
    public static SettingsResponse of(net.officefloor.hq.app.history.SheetSnapshot then, java.time.LocalDate date,
            List<String> grades) {
        java.util.Map<String, String> gradeTerms = new java.util.TreeMap<>();
        for (String g : grades) {
            Long days = then.valueOn("terms-" + g, date);
            if (days != null) gradeTerms.put(g, String.valueOf(days));
        }
        java.util.Map<String, String> gradeGrace = new java.util.TreeMap<>();
        for (String g : grades) {
            Long days = then.valueOn("grace-" + g, date);
            if (days != null) gradeGrace.put(g, String.valueOf(days));
        }
        java.util.Map<String, String> gradeProofThreshold = new java.util.TreeMap<>();
        for (String g : grades) {
            Long cents = then.valueOn("proof-threshold-" + g, date);
            if (cents != null) gradeProofThreshold.put(g, SettingsRepository.money(cents));
        }
        java.util.Map<String, String> gradeClerkLimit = new java.util.TreeMap<>();
        for (String g : grades) {
            Long cents = then.valueOn("clerk-limit-" + g, date);
            if (cents != null) gradeClerkLimit.put(g, SettingsRepository.money(cents));
        }
        return new SettingsResponse(SettingsRepository.money(then.valueOn("clerk-limit", date)), then.roles(),
                SettingsRepository.money(then.floor(date)),
                String.valueOf(then.valueOrStart("terms", date, SettingsRepository.DEFAULT_TERMS)),
                SettingsRepository.money(then.latePct(date)), policyDateText(then.policyDateSet()),
                policyDateText(then.periodNumberingFrom()), gradeTerms, SettingsRepository.money(then.cap(date)),
                dated(then.settings()), SettingsRepository.money(then.valueOn("proof-threshold", date)),
                then.permissions(), then.graceDays() == null ? "" : String.valueOf(then.graceDays()),
                then.delegations(), SettingsRepository.money(then.valueOn("note-threshold", date)),
                policyDateText(then.entryDate()), gradeGrace, gradeProofThreshold, SettingsRepository.money(then.pot()), "", "", "",
                SettingsRepository.roundingText(then.rounding(date)),
                SettingsRepository.money(then.valueOn("review-threshold", date)), "", "", "", "", gradeClerkLimit, "", "", "", "", "",
                then.policyVersions() == null ? List.of() : then.policyVersions());
    }

    private static java.util.Map<String, String> gradeTerms(String sheetId, SettingsRepository repository) {
        java.util.Map<String, String> out = new java.util.TreeMap<>();
        repository.gradeTerms(sheetId).forEach((g, d) -> out.put(g, String.valueOf(d)));
        return out;
    }

    private static java.util.Map<String, String> gradeGrace(String sheetId, SettingsRepository repository) {
        java.util.Map<String, String> out = new java.util.TreeMap<>();
        repository.gradeGrace(sheetId).forEach((g, d) -> out.put(g, String.valueOf(d)));
        return out;
    }

    private static java.util.Map<String, String> gradeProofThreshold(String sheetId, SettingsRepository repository) {
        java.util.Map<String, String> out = new java.util.TreeMap<>();
        repository.gradeProofThresholds(sheetId).forEach((g, c) -> out.put(g, SettingsRepository.money(c)));
        return out;
    }

    private static java.util.Map<String, String> gradeClerkLimit(String sheetId, SettingsRepository repository) {
        java.util.Map<String, String> out = new java.util.TreeMap<>();
        repository.gradeClerkLimits(sheetId).forEach((g, c) -> out.put(g, SettingsRepository.money(c)));
        return out;
    }

    private static java.util.Map<String, List<DatedValue>> dated(String sheetId, SettingsRepository repository) {
        return dated(repository.history(sheetId));
    }

    private static java.util.Map<String, List<DatedValue>> dated(
            java.util.Map<String, List<SettingsRepository.Dated>> history) {
        java.util.Map<String, List<DatedValue>> out = new java.util.TreeMap<>();
        history.forEach((key, values) -> out.put(key, values.stream()
                .map(d -> new DatedValue(d.from(), d.value() == null ? ""
                        : key.equals("rounding") ? SettingsRepository.roundingText(d.value())
                        : key.startsWith("terms") || key.startsWith("grace-") ? String.valueOf(d.value()) : SettingsRepository.money(d.value())))
                .toList()));
        return out;
    }

    private static String policyDateText(java.time.LocalDate date) {
        return date == null ? "" : date.toString();
    }
}
