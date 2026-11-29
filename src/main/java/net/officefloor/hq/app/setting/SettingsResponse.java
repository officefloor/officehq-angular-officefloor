package net.officefloor.hq.app.setting;

import java.util.List;

/**
 * The sheet's assigned roles, its clerk limit (two decimals; null: no limit) and its floor (two
 * decimals): a claim's live due is at least the floor; and its terms in days (a claim's due-by is its
 * date plus these); and its late percent (two decimals): an overdue claim gains, for each full 30 days
 * it is overdue, the one in force on that boundary date of its figure plus the charges of the boundaries before it (compounding); and its policy date (yyyy-mm-dd; null: blank, so the sheet's today);
 * and its period numbering from-date (yyyy-mm-dd; null: blank, so claims take sheet-wide numbers);
 * and each grade's own terms in days, by grade (a grade without its own uses the sheet's terms);
 * and its cap (two decimals; null: blank, no cap): a person's due-total is at most it.
 * The dated settings show the value in force on the sheet's today; {@code dated} holds every value
 * recorded for each dated key by from-date, earliest first. {@code perms} holds each action's
 * permission entry (comma separated roles; "" when blank: the standing rule). {@code graceDays} is the
 * grace days (null: blank, off). {@code entryDate} is the entry date (yyyy-mm-dd; null: blank, off), a new claim's default date. {@code pot} is the pot (two decimals; null: blank, none). {@code parent} is the parent sheet id (null: none). {@code fiscalStartMonth} is the month (1 to 12) the fiscal year starts in. {@code alertThreshold} is the alert threshold (two decimals; null: blank, off). {@code escalateAfter} is the escalation gap in days (null: blank, off). {@code reviewSla} is the review SLA in days (null: blank, none). {@code proofKinds} is the proof kinds, comma separated ("": blank, none). {@code defaultGrade} is the default grade of a new person (null: blank, A). {@code scoreMid} and {@code scoreHigh} are the score thresholds (whole numbers; null: blank): while both are set each person shows a band. {@code scoreLog} is whether the score log is on. {@code maxOpen} is the maximum of OPEN or PENDING claims per person (null: blank, none). {@code pendingSla} is the pending SLA in days (null: blank, none). {@code delegations} holds the delegations of the steward role, in the order made. {@code policyVersions} holds each policy version's from-date (null: none, in force always), in version order: the current version is their count, and a claim's the count of those on or before its date (or with none).
 */
public record SettingsResponse(List<RoleResponse> roles, String clerkLimit, String floor, int terms, String latePct, String policyDate, String periodNumberingFrom,
        java.util.Map<String, Integer> gradeTerms, String cap,
        java.util.Map<String, List<SettingRepository.DatedValue>> dated,
        java.util.Map<String, String> perms, Integer graceDays, List<DelegationResponse> delegations, String entryDate, String pot, String parent, int fiscalStartMonth, String alertThreshold, Integer escalateAfter, Integer reviewSla, String proofKinds, String defaultGrade, Integer scoreMid, Integer scoreHigh, boolean scoreLog, Integer maxOpen, Integer pendingSla,
        List<String> policyVersions) {

    /** These settings naming another parent sheet. */
    public SettingsResponse withParent(String parent) {
        return new SettingsResponse(roles, clerkLimit, floor, terms, latePct, policyDate, periodNumberingFrom, gradeTerms, cap,
                dated, perms, graceDays, delegations, entryDate, pot, parent, fiscalStartMonth, alertThreshold, escalateAfter, reviewSla, proofKinds, defaultGrade, scoreMid, scoreHigh, scoreLog, maxOpen, pendingSla, policyVersions);
    }

    /** The sheet's settings now. */
    public static SettingsResponse of(String id, SettingRepository settings) {
        return new SettingsResponse(settings.roles(id), settings.clerkLimitText(id),
                settings.floor(id).toPlainString(), settings.terms(id), settings.latePct(id).toPlainString(),
                settings.policyDateSet(id), settings.periodNumberingFromSet(id), settings.gradeTerms(id),
                settings.cap(id) == null ? null : settings.cap(id).toPlainString(), settings.datedValues(id), settings.perms(id),
                settings.graceDays(id), settings.delegations(id), settings.entryDateSet(id), settings.potSet(id), settings.parentSet(id),
                settings.fiscalStartMonth(id), settings.alertThresholdSet(id), settings.escalateAfter(id), settings.reviewSla(id),
                String.join(",", settings.proofKinds(id)), settings.defaultGradeSet(id),
                settings.scoreThreshold(id, SettingRepository.SCORE_MID), settings.scoreThreshold(id, SettingRepository.SCORE_HIGH),
                settings.scoreLog(id), settings.maxOpen(id), settings.pendingSla(id),
                settings.policyVersionFroms(id));
    }
}
