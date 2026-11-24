package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/** Record each setting saved in the audit file (once the change is written): the clerk limit
 *  (blank when no limit), then the floor, then the terms, then the late percent, then the policy date (blank when none), then
 *  the period numbering, then each grade's own terms (blank when none), then the cap. A dated
 *  setting saved from a from-date given ends its line with from=<date>. */
public class AuditSettingChanged {

    public void audit(@Val SettingsInput input, @Val Sheet sheet, SheetRepository repository, Audit audit,
            HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        String user = Audit.user(http);
        if (input.clerkLimitGiven()) {
            dated(audit, sheet, user, input, Sheet.CLERK_LIMIT,
                    input.clerkLimit() == null ? "" : input.clerkLimit().toPlainString());
        }
        if (input.floor() != null) {
            dated(audit, sheet, user, input, Sheet.FLOOR, input.floor().toPlainString());
        }
        if (input.terms() != null) {
            dated(audit, sheet, user, input, Sheet.TERMS, String.valueOf(input.terms()));
        }
        if (input.latePct() != null) {
            dated(audit, sheet, user, input, Sheet.LATE_PCT, input.latePct().toPlainString());
        }
        if (input.policyDateGiven()) {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=policy-date",
                    "value=" + (input.policyDate() == null ? "" : input.policyDate().toString()));
        }
        if (input.periodNumberingFromGiven()) {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=period-numbering-from",
                    "value=" + (input.periodNumberingFrom() == null ? "" : input.periodNumberingFrom().toString()));
        }
        input.gradeTerms().forEach((grade, days) -> dated(audit, sheet, user, input, Sheet.gradeTermsKey(grade),
                days.map(String::valueOf).orElse("")));
        if (input.capGiven()) {
            dated(audit, sheet, user, input, Sheet.CAP, input.cap() == null ? "" : input.cap().toPlainString());
        }
        if (input.proofThresholdGiven()) {
            dated(audit, sheet, user, input, Sheet.PROOF_THRESHOLD,
                    input.proofThreshold() == null ? "" : input.proofThreshold().toPlainString());
        }
        input.perms().forEach((action, roles) -> audit.change("SETTING_CHANGED", sheet.getId(), user,
                "key=" + Sheet.permKey(action), "value=" + roles));
        if (input.graceDaysGiven()) {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=grace-days",
                    "value=" + (input.graceDays() == null ? "" : String.valueOf(input.graceDays())));
        }
        if (input.noteThresholdGiven()) {
            dated(audit, sheet, user, input, Sheet.NOTE_THRESHOLD,
                    input.noteThreshold() == null ? "" : input.noteThreshold().toPlainString());
        }
        if (input.entryDateGiven()) {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=entry-date",
                    "value=" + (input.entryDate() == null ? "" : input.entryDate().toString()));
        }
        input.gradeGrace().forEach((grade, days) -> dated(audit, sheet, user, input, Sheet.gradeGraceKey(grade),
                days.map(String::valueOf).orElse("")));
        input.gradeProof().forEach((grade, value) -> dated(audit, sheet, user, input, Sheet.gradeProofKey(grade),
                value.map(BigDecimal::toPlainString).orElse("")));
        input.gradeClerkLimit().forEach((grade, value) -> dated(audit, sheet, user, input, Sheet.gradeClerkLimitKey(grade),
                value.map(BigDecimal::toPlainString).orElse("")));
        if (input.roundingGiven()) {
            dated(audit, sheet, user, input, Sheet.ROUNDING, input.rounding() == null ? "" : input.rounding());
        }
        if (input.reviewThresholdGiven()) {
            dated(audit, sheet, user, input, Sheet.REVIEW_THRESHOLD,
                    input.reviewThreshold() == null ? "" : input.reviewThreshold().toPlainString());
        }
        if (input.potGiven()) {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=pot",
                    "value=" + (input.pot() == null ? "" : input.pot().toPlainString()));
        }
        if (input.alertThresholdGiven()) {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=alert-threshold",
                    "value=" + (input.alertThreshold() == null ? "" : input.alertThreshold().toPlainString()));
        }
        if (input.escalateAfterGiven()) {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=escalate-after",
                    "value=" + (input.escalateAfter() == null ? "" : input.escalateAfter()));
        }
        if (input.reviewSlaGiven()) {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=review-sla",
                    "value=" + (input.reviewSla() == null ? "" : input.reviewSla()));
        }
        if (input.pendingSlaGiven()) {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=pending-sla",
                    "value=" + (input.pendingSla() == null ? "" : input.pendingSla()));
        }
        if (input.maxOpenGiven()) {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=max-open",
                    "value=" + (input.maxOpen() == null ? "" : input.maxOpen()));
        }
        if (input.scoreMidGiven()) {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=score-mid",
                    "value=" + (input.scoreMid() == null ? "" : input.scoreMid()));
        }
        if (input.scoreHighGiven()) {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=score-high",
                    "value=" + (input.scoreHigh() == null ? "" : input.scoreHigh()));
        }
        if (input.scoreLogGiven()) {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=score-log",
                    "value=" + (input.scoreLog() ? "on" : ""));
        }
        if (input.proofKindsGiven()) {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=proof-kinds",
                    "value=" + (input.proofKinds() == null ? "" : input.proofKinds()));
        }
        if (input.defaultGradeGiven()) {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=default-grade",
                    "value=" + (input.defaultGrade() == null ? "" : input.defaultGrade()));
        }
        if (input.fiscalStartMonth() != null) {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=fiscal-start-month",
                    "value=" + input.fiscalStartMonth());
        }
        if (input.parentGiven()) {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=parent",
                    "value=" + (input.parent() == null ? "" : input.parent()));
        }
    }

    private static void dated(Audit audit, Sheet sheet, String user, SettingsInput input, String key, String value) {
        LocalDate from = input.fromOf(key);
        if (from == null) {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=" + key, "value=" + value);
        } else {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=" + key, "value=" + value, "from=" + from);
        }
    }
}
