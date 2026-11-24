package net.officefloor.hq.app.setting;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/** Store the settings given. A setting that carries a figure (the clerk limit, floor, terms, late
 *  percent, a grade's terms, cap) is recorded from its from-date (default the sheet's today), keeping
 *  the values already recorded; one already recorded from that date is replaced. The policy date and
 *  period numbering are not dated. Each change to a policy setting (see {@link Sheet#POLICY_KEYS})
 *  makes a new policy version, in force from its from-date. */
public class ApplySettings {

    public void apply(@Val SettingsInput input, @Val Sheet sheet, SheetRepository repository)
            throws InvalidSettingException {
        if (input.parentGiven() && input.parent() != null) {
            checkParent(sheet.getId(), input.parent(), repository); // refused before anything is changed
        }
        if (input.defaultGradeGiven() && input.defaultGrade() != null && !sheet.hasGrade(input.defaultGrade())) {
            throw new InvalidSettingException("The default grade must be one of the sheet's grades, or blank for A.");
        }
        if (input.clerkLimitGiven()) {
            record(sheet, input, Sheet.CLERK_LIMIT, money(input.clerkLimit()));
        }
        if (input.floor() != null) {
            record(sheet, input, Sheet.FLOOR, money(input.floor()));
        }
        if (input.terms() != null) {
            record(sheet, input, Sheet.TERMS, String.valueOf(input.terms()));
        }
        if (input.latePct() != null) {
            record(sheet, input, Sheet.LATE_PCT, money(input.latePct()));
        }
        if (input.policyDateGiven()) {
            sheet.setPolicyDate(input.policyDate());
        }
        if (input.periodNumberingFromGiven()) {
            sheet.setPeriodNumberingFrom(input.periodNumberingFrom());
        }
        input.gradeTerms().forEach((grade, days) -> record(sheet, input, Sheet.gradeTermsKey(grade),
                days.map(String::valueOf).orElse(null)));
        if (input.capGiven()) {
            record(sheet, input, Sheet.CAP, money(input.cap()));
        }
        if (input.proofThresholdGiven()) {
            record(sheet, input, Sheet.PROOF_THRESHOLD, money(input.proofThreshold()));
        }
        if (input.noteThresholdGiven()) {
            record(sheet, input, Sheet.NOTE_THRESHOLD, money(input.noteThreshold()));
        }
        input.perms().forEach(sheet::setPermission);
        if (input.graceDaysGiven()) {
            sheet.setGraceDays(input.graceDays());
        }
        if (input.entryDateGiven()) {
            sheet.setEntryDate(input.entryDate());
        }
        input.gradeGrace().forEach((grade, days) -> record(sheet, input, Sheet.gradeGraceKey(grade),
                days.map(String::valueOf).orElse(null)));
        input.gradeClerkLimit().forEach((grade, value) -> record(sheet, input, Sheet.gradeClerkLimitKey(grade),
                value.map(ApplySettings::money).orElse(null)));
        input.gradeProof().forEach((grade, value) -> record(sheet, input, Sheet.gradeProofKey(grade),
                value.map(ApplySettings::money).orElse(null)));
        if (input.roundingGiven()) {
            record(sheet, input, Sheet.ROUNDING, input.rounding());
        }
        if (input.reviewThresholdGiven()) {
            record(sheet, input, Sheet.REVIEW_THRESHOLD, money(input.reviewThreshold()));
        }
        if (input.potGiven()) {
            sheet.setPot(input.pot());
        }
        if (input.alertThresholdGiven()) {
            sheet.setAlertThreshold(input.alertThreshold());
        }
        if (input.escalateAfterGiven()) {
            sheet.setEscalateAfter(input.escalateAfter());
        }
        if (input.reviewSlaGiven()) {
            sheet.setReviewSla(input.reviewSla());
        }
        if (input.pendingSlaGiven()) {
            sheet.setPendingSla(input.pendingSla());
        }
        if (input.maxOpenGiven()) {
            sheet.setMaxOpen(input.maxOpen());
        }
        if (input.scoreMidGiven()) {
            sheet.setScoreMid(input.scoreMid());
        }
        if (input.scoreHighGiven()) {
            sheet.setScoreHigh(input.scoreHigh());
        }
        if (input.scoreLogGiven()) {
            sheet.setScoreLog(input.scoreLog());
        }
        if (input.proofKindsGiven()) {
            sheet.setProofKinds(input.proofKinds());
        }
        if (input.defaultGradeGiven()) {
            sheet.setDefaultGrade(input.defaultGrade());
        }
        if (input.fiscalStartMonth() != null) {
            sheet.setFiscalStartMonth(input.fiscalStartMonth());
        }
        if (input.parentGiven()) {
            sheet.setParent(input.parent());
        }
        repository.save(sheet);
    }

    /** A sheet's parent must be another sheet already loaded, and not one that has this sheet as an ancestor. */
    private static void checkParent(String sheetId, String parent, SheetRepository repository)
            throws InvalidSettingException {
        if (parent.equals(sheetId)) {
            throw new InvalidSettingException("A sheet cannot be its own parent.");
        }
        if (!repository.existsById(parent)) {
            throw new InvalidSettingException("The parent must be a sheet that has been loaded: " + parent + ".");
        }
        java.util.Set<String> seen = new java.util.HashSet<>();
        String id = parent;
        while (id != null && seen.add(id)) {
            if (id.equals(sheetId)) {
                throw new InvalidSettingException(
                        "Sheet " + parent + " has this sheet as an ancestor, so it cannot be its parent.");
            }
            id = repository.findById(id).map(Sheet::getParent).orElse(null);
        }
    }

    private static void record(Sheet sheet, SettingsInput input, String key, String value) {
        LocalDate from = input.fromOf(key);
        LocalDate in = from != null ? from : sheet.getToday();
        sheet.recordSetting(key, in, value);
        if (Sheet.POLICY_KEYS.contains(key)) {
            sheet.addPolicyVersion(in, key, value); // every change to a policy setting is a new policy version
        }
    }

    private static String money(BigDecimal value) {
        return value == null ? null : value.setScale(2).toPlainString();
    }
}
