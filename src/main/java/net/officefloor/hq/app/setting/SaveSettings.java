package net.officefloor.hq.app.setting;

import net.officefloor.plugin.variable.Val;

/** Stores the settings the save changes: the clerk limit (null for none) the floor, the terms and each grade's own terms. */
public class SaveSettings {
    public void save(@Val ValidSettings settings, SettingRepository repository) {
        if (settings.setClerkLimit()) {
            saveDated(settings, repository, SettingRepository.CLERK_LIMIT, settings.clerkLimit(),
                    settings.by());
        }
        if (settings.setFloor()) {
            saveDated(settings, repository, SettingRepository.FLOOR, settings.floor(), settings.by());
        }
        if (settings.setLatePct()) {
            saveDated(settings, repository, SettingRepository.LATE_PCT, settings.latePct(), settings.by());
        }
        if (settings.setPolicyDate()) {
            repository.setSetting(settings.sheetId(), SettingRepository.POLICY_DATE, settings.policyDate(), settings.by());
        }
        if (settings.setPeriodNumberingFrom()) {
            repository.setSetting(settings.sheetId(), SettingRepository.PERIOD_NUMBERING_FROM,
                    settings.periodNumberingFrom(), settings.by());
        }
        if (settings.setEntryDate()) {
            repository.setSetting(settings.sheetId(), SettingRepository.ENTRY_DATE, settings.entryDate(), settings.by());
        }
        if (settings.setPot()) {
            repository.setSetting(settings.sheetId(), SettingRepository.POT, settings.pot(), settings.by());
        }
        if (settings.setAlertThreshold()) {
            repository.setSetting(settings.sheetId(), SettingRepository.ALERT_THRESHOLD, settings.alertThreshold(), settings.by());
        }
        if (settings.setParent()) {
            repository.setSetting(settings.sheetId(), SettingRepository.PARENT, settings.parent(), settings.by());
        }
        if (settings.setFiscalStartMonth()) {
            repository.setSetting(settings.sheetId(), SettingRepository.FISCAL_START_MONTH, settings.fiscalStartMonth(), settings.by());
        }
        if (settings.setGraceDays()) {
            repository.setSetting(settings.sheetId(), SettingRepository.GRACE_DAYS, settings.graceDays(), settings.by());
        }
        if (settings.setEscalateAfter()) {
            repository.setSetting(settings.sheetId(), SettingRepository.ESCALATE_AFTER, settings.escalateAfter(), settings.by());
        }
        if (settings.setReviewSla()) {
            repository.setSetting(settings.sheetId(), SettingRepository.REVIEW_SLA, settings.reviewSla(), settings.by());
        }
        if (settings.setPendingSla()) {
            repository.setSetting(settings.sheetId(), SettingRepository.PENDING_SLA, settings.pendingSla(), settings.by());
        }
        if (settings.setDefaultGrade()) {
            repository.setSetting(settings.sheetId(), SettingRepository.DEFAULT_GRADE, settings.defaultGrade(), settings.by());
        }
        if (settings.setScoreMid()) {
            repository.setSetting(settings.sheetId(), SettingRepository.SCORE_MID, settings.scoreMid(), settings.by());
        }
        if (settings.setScoreHigh()) {
            repository.setSetting(settings.sheetId(), SettingRepository.SCORE_HIGH, settings.scoreHigh(), settings.by());
        }
        if (settings.setScoreLog()) {
            repository.setSetting(settings.sheetId(), SettingRepository.SCORE_LOG, settings.scoreLog(), settings.by());
        }
        if (settings.setMaxOpen()) {
            repository.setSetting(settings.sheetId(), SettingRepository.MAX_OPEN, settings.maxOpen(), settings.by());
        }
        if (settings.setProofKinds()) {
            repository.setSetting(settings.sheetId(), SettingRepository.PROOF_KINDS, settings.proofKinds(), settings.by());
        }
        if (settings.setTerms()) {
            saveDated(settings, repository, SettingRepository.TERMS, settings.terms(), settings.by());
        }
        if (settings.setCap()) {
            saveDated(settings, repository, SettingRepository.CAP, settings.cap(), settings.by());
        }
        if (settings.setProofThreshold()) {
            saveDated(settings, repository, SettingRepository.PROOF_THRESHOLD, settings.proofThreshold(), settings.by());
        }
        if (settings.setNoteThreshold()) {
            saveDated(settings, repository, SettingRepository.NOTE_THRESHOLD, settings.noteThreshold(), settings.by());
        }
        if (settings.setReviewThreshold()) {
            saveDated(settings, repository, SettingRepository.REVIEW_THRESHOLD, settings.reviewThreshold(), settings.by());
        }
        if (settings.setRounding()) {
            saveDated(settings, repository, SettingRepository.ROUNDING, settings.rounding(), settings.by());
        }
        settings.perms().forEach((key, roles) -> repository.setSetting(settings.sheetId(), key, roles, settings.by()));
        settings.gradeTerms().forEach((grade, days) -> saveDated(settings, repository,
                SettingRepository.gradeTermsKey(grade), days, settings.by()));
        settings.gradeGrace().forEach((grade, days) -> saveDated(settings, repository,
                SettingRepository.gradeGraceKey(grade), days, settings.by()));
        settings.gradeProof().forEach((grade, amount) -> saveDated(settings, repository,
                SettingRepository.gradeProofKey(grade), amount, settings.by()));
        settings.gradeClerkLimit().forEach((grade, amount) -> saveDated(settings, repository,
                SettingRepository.gradeClerkLimitKey(grade), amount, settings.by()));
    }

    /** Records a dated setting's value from its from-date, the sheet's today when none was given. */
    private static void saveDated(ValidSettings settings, SettingRepository repository, String key, String value, String by) {
        String from = settings.fromOf(key);
        repository.setSettingFrom(settings.sheetId(), key,
                from == null ? repository.today(settings.sheetId()) : java.time.LocalDate.parse(from), value, by);
    }
}
