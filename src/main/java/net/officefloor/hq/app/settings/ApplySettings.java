package net.officefloor.hq.app.settings;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Save the settings being changed; a new floor moves the live dues, so the figures that moved are recorded. */
public class ApplySettings {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidSettings request, SheetRepository sheets,
            SettingsRepository settings, Audit audit, Rollup rollup, Out<SettingsResponse> out)
            throws SheetNotFoundException {
        String id = sheetId.trim();
        if (sheets.today(id).isEmpty()) {
            throw new SheetNotFoundException(id);
        }
        Rollup.Snapshot before = rollup.take(id);
        java.time.LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        if (request.clerkLimitChanged()) {
            dated(id, request, SettingsRepository.CLERK_LIMIT,
                    request.clerkLimit() == null ? null : request.clerkLimit().toPlainString(), today, settings, audit);
        }
        for (java.util.Map.Entry<String, java.util.Optional<java.math.BigDecimal>> e : request.gradeClerkLimit().entrySet()) {
            dated(id, request, SettingsRepository.gradeClerkLimitKey(e.getKey()),
                    e.getValue().map(java.math.BigDecimal::toPlainString).orElse(null), today, settings, audit);
        }
        if (request.floor() != null) {
            dated(id, request, SettingsRepository.FLOOR, request.floor().toPlainString(), today, settings, audit);
        }
        if (request.terms() != null) {
            dated(id, request, SettingsRepository.TERMS, String.valueOf(request.terms()), today, settings, audit);
        }
        for (java.util.Map.Entry<String, java.util.Optional<Integer>> e : request.gradeTerms().entrySet()) {
            dated(id, request, SettingsRepository.gradeTermsKey(e.getKey()), e.getValue().map(String::valueOf).orElse(null),
                    today, settings, audit);
        }
        for (java.util.Map.Entry<String, java.util.Optional<Integer>> e : request.gradeGrace().entrySet()) {
            dated(id, request, SettingsRepository.gradeGraceKey(e.getKey()), e.getValue().map(String::valueOf).orElse(null),
                    today, settings, audit);
        }
        if (request.latePct() != null) {
            dated(id, request, SettingsRepository.LATE_PCT, request.latePct().toPlainString(), today, settings, audit);
        }
        if (request.roundingChanged()) {
            dated(id, request, SettingsRepository.ROUNDING, request.rounding(), today, settings, audit);
        }
        if (request.policyDateChanged()) {
            settings.setPolicyDate(id, request.policyDate());
            audit.change("SETTING_CHANGED", id, request.user(), "key=policy-date",
                    "value=" + (request.policyDate() == null ? "" : request.policyDate().toString()));
        }
        if (request.periodNumberingFromChanged()) {
            settings.setPeriodNumberingFrom(id, request.periodNumberingFrom());
            audit.change("SETTING_CHANGED", id, request.user(), "key=period-numbering-from",
                    "value=" + (request.periodNumberingFrom() == null ? "" : request.periodNumberingFrom().toString()));
        }
        if (request.capChanged()) {
            dated(id, request, SettingsRepository.CAP, request.cap() == null ? null : request.cap().toPlainString(),
                    today, settings, audit);
        }
        if (request.proofThresholdChanged()) {
            dated(id, request, SettingsRepository.PROOF_THRESHOLD,
                    request.proofThreshold() == null ? null : request.proofThreshold().toPlainString(), today, settings, audit);
        }
        for (java.util.Map.Entry<String, java.util.Optional<java.math.BigDecimal>> e : request.gradeProofThreshold().entrySet()) {
            dated(id, request, SettingsRepository.gradeProofThresholdKey(e.getKey()),
                    e.getValue().map(java.math.BigDecimal::toPlainString).orElse(null), today, settings, audit);
        }
        if (request.noteThresholdChanged()) {
            dated(id, request, SettingsRepository.NOTE_THRESHOLD,
                    request.noteThreshold() == null ? null : request.noteThreshold().toPlainString(), today, settings, audit);
        }
        if (request.reviewThresholdChanged()) {
            dated(id, request, SettingsRepository.REVIEW_THRESHOLD,
                    request.reviewThreshold() == null ? null : request.reviewThreshold().toPlainString(), today, settings,
                    audit);
        }
        for (java.util.Map.Entry<String, String> e : request.permissions().entrySet()) {
            settings.setPermission(id, e.getKey(), e.getValue());
            audit.change("SETTING_CHANGED", id, request.user(), "key=perm-" + e.getKey(), "value=" + e.getValue());
        }
        if (request.graceDaysChanged()) {
            settings.setGraceDays(id, request.graceDays());
            audit.change("SETTING_CHANGED", id, request.user(), "key=grace-days",
                    "value=" + (request.graceDays() == null ? "" : request.graceDays().toString()));
        }
        if (request.escalateAfterChanged()) {
            settings.setEscalateAfter(id, request.escalateAfter());
            audit.change("SETTING_CHANGED", id, request.user(), "key=escalate-after",
                    "value=" + (request.escalateAfter() == null ? "" : request.escalateAfter().toString()));
        }
        if (request.reviewSlaChanged()) {
            settings.setReviewSla(id, request.reviewSla());
            audit.change("SETTING_CHANGED", id, request.user(), "key=review-sla",
                    "value=" + (request.reviewSla() == null ? "" : request.reviewSla().toString()));
        }
        if (request.pendingSlaChanged()) {
            settings.setPendingSla(id, request.pendingSla());
            audit.change("SETTING_CHANGED", id, request.user(), "key=pending-sla",
                    "value=" + (request.pendingSla() == null ? "" : request.pendingSla().toString()));
        }
        if (request.maxOpenChanged()) {
            settings.setMaxOpen(id, request.maxOpen());
            audit.change("SETTING_CHANGED", id, request.user(), "key=max-open",
                    "value=" + (request.maxOpen() == null ? "" : request.maxOpen().toString()));
        }
        if (request.scoreLogChanged()) {
            settings.setScoreLog(id, request.scoreLog());
            audit.change("SETTING_CHANGED", id, request.user(), "key=score-log",
                    "value=" + (request.scoreLog() ? "on" : ""));
        }
        if (request.scoreMidChanged()) {
            settings.setScoreMid(id, request.scoreMid());
            audit.change("SETTING_CHANGED", id, request.user(), "key=score-mid",
                    "value=" + (request.scoreMid() == null ? "" : request.scoreMid().toString()));
        }
        if (request.scoreHighChanged()) {
            settings.setScoreHigh(id, request.scoreHigh());
            audit.change("SETTING_CHANGED", id, request.user(), "key=score-high",
                    "value=" + (request.scoreHigh() == null ? "" : request.scoreHigh().toString()));
        }
        if (request.proofKindsChanged()) {
            settings.setProofKinds(id, request.proofKinds());
            audit.change("SETTING_CHANGED", id, request.user(), "key=proof-kinds",
                    "value=" + (request.proofKinds() == null ? "" : request.proofKinds()));
        }
        if (request.defaultGradeChanged()) {
            settings.setDefaultGrade(id, request.defaultGrade());
            audit.change("SETTING_CHANGED", id, request.user(), "key=default-grade",
                    "value=" + (request.defaultGrade() == null ? "" : request.defaultGrade()));
        }
        if (request.entryDateChanged()) {
            settings.setEntryDate(id, request.entryDate());
            audit.change("SETTING_CHANGED", id, request.user(), "key=entry-date",
                    "value=" + (request.entryDate() == null ? "" : request.entryDate().toString()));
        }
        if (request.potChanged()) {
            settings.setPot(id, request.pot());
            audit.change("SETTING_CHANGED", id, request.user(), "key=pot",
                    "value=" + (request.pot() == null ? "" : request.pot().toPlainString()));
        }
        if (request.alertThresholdChanged()) {
            settings.setAlertThreshold(id, request.alertThreshold());
            audit.change("SETTING_CHANGED", id, request.user(), "key=alert-threshold",
                    "value=" + (request.alertThreshold() == null ? "" : request.alertThreshold().toPlainString()));
        }
        if (request.parentChanged()) {
            settings.setParent(id, request.parent());
            audit.change("SETTING_CHANGED", id, request.user(), "key=parent",
                    "value=" + (request.parent() == null ? "" : request.parent()));
        }
        if (request.fiscalStartMonth() != null) {
            settings.setFiscalStartMonth(id, request.fiscalStartMonth());
            audit.change("SETTING_CHANGED", id, request.user(), "key=fiscal-start-month",
                    "value=" + request.fiscalStartMonth());
        }
        rollup.record(id, request.user(), before);
        out.set(settings.settings(id));
    }

    /**
     * Record a dated setting's value (null: blank) from its from-date, the sheet's today when none was
     * given; the change is audited with from=<date> at its end when one was given.
     */
    private static void dated(String id, ValidSettings request, String key, String value, java.time.LocalDate today,
            SettingsRepository settings, Audit audit) {
        java.time.LocalDate given = request.fromOf(key);
        java.time.LocalDate from = given == null ? today : given;
        settings.setDated(id, key, from, value);
        if (SettingsRepository.POLICY.contains(key)) {
            settings.addPolicyVersion(id, key, value, from);
        }
        String shown = "value=" + (value == null ? "" : value);
        if (given == null) {
            audit.change("SETTING_CHANGED", id, request.user(), "key=" + key, shown);
        } else {
            audit.change("SETTING_CHANGED", id, request.user(), "key=" + key, shown, "from=" + given);
        }
    }
}
