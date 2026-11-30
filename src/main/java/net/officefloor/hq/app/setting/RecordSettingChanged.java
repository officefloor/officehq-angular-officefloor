package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.plugin.variable.Val;

/**
 * Records each saved setting in the audit file, once every rule has let it through, then the figures
 * the change moved (a new floor moves live dues).
 */
public class RecordSettingChanged {
    public void record(@Val ValidSettings settings, Audit audit, Rollup rollup) {
        if (settings.setClerkLimit()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.CLERK_LIMIT + " value="
                    + (settings.clerkLimit() == null ? "" : settings.clerkLimit())
                    + settings.fromText(SettingRepository.CLERK_LIMIT));
        }
        if (settings.setFloor()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.FLOOR + " value=" + settings.floor() + settings.fromText(SettingRepository.FLOOR));
        }
        if (settings.setTerms()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.TERMS + " value=" + settings.terms() + settings.fromText(SettingRepository.TERMS));
        }
        settings.gradeTerms().forEach((grade, days) -> audit.record("SETTING_CHANGED sheet=" + settings.sheetId()
                + " by=" + settings.by() + " key=" + SettingRepository.gradeTermsKey(grade) + " value=" + days
                + settings.fromText(SettingRepository.gradeTermsKey(grade))));
        if (settings.setLatePct()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.LATE_PCT + " value=" + settings.latePct() + settings.fromText(SettingRepository.LATE_PCT));
        }
        if (settings.setPolicyDate()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.POLICY_DATE + " value=" + settings.policyDate());
        }
        if (settings.setPeriodNumberingFrom()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.PERIOD_NUMBERING_FROM + " value=" + settings.periodNumberingFrom());
        }
        if (settings.setGraceDays()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.GRACE_DAYS + " value=" + settings.graceDays());
        }
        if (settings.setEscalateAfter()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.ESCALATE_AFTER + " value=" + settings.escalateAfter());
        }
        if (settings.setReviewSla()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.REVIEW_SLA + " value=" + settings.reviewSla());
        }
        if (settings.setPendingSla()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.PENDING_SLA + " value=" + settings.pendingSla());
        }
        if (settings.setCap()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.CAP + " value=" + (settings.cap() == null ? "" : settings.cap())
                    + settings.fromText(SettingRepository.CAP));
        }
        if (settings.setProofThreshold()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.PROOF_THRESHOLD + " value="
                    + (settings.proofThreshold() == null ? "" : settings.proofThreshold())
                    + settings.fromText(SettingRepository.PROOF_THRESHOLD));
        }
        if (settings.setProofKinds()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.PROOF_KINDS + " value=" + settings.proofKinds());
        }
        if (settings.setNoteThreshold()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.NOTE_THRESHOLD + " value="
                    + (settings.noteThreshold() == null ? "" : settings.noteThreshold())
                    + settings.fromText(SettingRepository.NOTE_THRESHOLD));
        }
        if (settings.setReviewThreshold()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.REVIEW_THRESHOLD + " value="
                    + (settings.reviewThreshold() == null ? "" : settings.reviewThreshold())
                    + settings.fromText(SettingRepository.REVIEW_THRESHOLD));
        }
        if (settings.setRounding()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.ROUNDING + " value=" + settings.rounding()
                    + settings.fromText(SettingRepository.ROUNDING));
        }
        if (settings.setEntryDate()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.ENTRY_DATE + " value=" + settings.entryDate());
        }
        if (settings.setDefaultGrade()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.DEFAULT_GRADE + " value=" + settings.defaultGrade());
        }
        if (settings.setScoreMid()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.SCORE_MID + " value=" + settings.scoreMid());
        }
        if (settings.setScoreHigh()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.SCORE_HIGH + " value=" + settings.scoreHigh());
        }
        if (settings.setScoreLog()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.SCORE_LOG + " value=" + settings.scoreLog());
        }
        if (settings.setMaxOpen()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.MAX_OPEN + " value=" + settings.maxOpen());
        }
        if (settings.setPot()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.POT + " value=" + settings.pot());
        }
        if (settings.setAlertThreshold()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.ALERT_THRESHOLD + " value=" + settings.alertThreshold());
        }
        if (settings.setParent()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.PARENT + " value=" + settings.parent());
        }
        if (settings.setFiscalStartMonth()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.FISCAL_START_MONTH + " value=" + settings.fiscalStartMonth());
        }
        settings.perms().forEach((key, roles) -> audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by="
                + settings.by() + " key=" + key + " value=" + roles));
        settings.gradeGrace().forEach((grade, days) -> audit.record("SETTING_CHANGED sheet=" + settings.sheetId()
                + " by=" + settings.by() + " key=" + SettingRepository.gradeGraceKey(grade) + " value=" + days
                + settings.fromText(SettingRepository.gradeGraceKey(grade))));
        settings.gradeProof().forEach((grade, amount) -> audit.record("SETTING_CHANGED sheet=" + settings.sheetId()
                + " by=" + settings.by() + " key=" + SettingRepository.gradeProofKey(grade) + " value=" + amount
                + settings.fromText(SettingRepository.gradeProofKey(grade))));
        settings.gradeClerkLimit().forEach((grade, amount) -> audit.record("SETTING_CHANGED sheet=" + settings.sheetId()
                + " by=" + settings.by() + " key=" + SettingRepository.gradeClerkLimitKey(grade) + " value=" + amount
                + settings.fromText(SettingRepository.gradeClerkLimitKey(grade))));
        rollup.record(settings.sheetId(), settings.by());
    }
}
