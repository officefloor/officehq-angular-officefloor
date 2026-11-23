package net.officefloor.hq.app.setting;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.variable.Val;

/**
 * Store the settings and record each one saved, then whatever figures the floor or the cap moved. A
 * setting that carries a figure is recorded from its from-date (the sheet's today when none is given),
 * keeping the values already recorded from other dates.
 */
public class ApplySettings {
    public void apply(@Val SettingsChange change, SettingsRepository repository, Audit audit, Rollup rollup) {
        Rollup.Snapshot before = rollup.snapshot(change.sheetId());
        LocalDate today = repository.today(change.sheetId());
        if (change.clerkLimit() != null) {
            dated(change, repository, audit, today, SettingsRepository.CLERK_LIMIT, change.clerkLimit());
        }
        if (change.gradeClerk() != null) {
            for (String grade : SettingsRepository.GRADES) {
                String amount = change.gradeClerk().get(grade);
                if (amount != null) {
                    dated(change, repository, audit, today, SettingsRepository.clerkKey(grade), amount);
                }
            }
        }
        if (change.floor() != null) {
            dated(change, repository, audit, today, SettingsRepository.FLOOR, change.floor());
        }
        if (change.terms() != null) {
            dated(change, repository, audit, today, SettingsRepository.TERMS, change.terms());
        }
        if (change.gradeTerms() != null) {
            for (String grade : SettingsRepository.GRADES) {
                String days = change.gradeTerms().get(grade);
                if (days != null) {
                    dated(change, repository, audit, today, SettingsRepository.termsKey(grade), days);
                }
            }
        }
        if (change.gradeGrace() != null) {
            for (String grade : SettingsRepository.GRADES) {
                String days = change.gradeGrace().get(grade);
                if (days != null) {
                    dated(change, repository, audit, today, SettingsRepository.graceKey(grade), days);
                }
            }
        }
        if (change.gradeProof() != null) {
            for (String grade : SettingsRepository.GRADES) {
                String amount = change.gradeProof().get(grade);
                if (amount != null) {
                    dated(change, repository, audit, today, SettingsRepository.proofKey(grade), amount);
                }
            }
        }
        if (change.latePct() != null) {
            dated(change, repository, audit, today, SettingsRepository.LATE_PCT, change.latePct());
        }
        if (change.policyDate() != null) {
            repository.set(change.sheetId(), SettingsRepository.POLICY_DATE, change.policyDate());
            record(audit, change, SettingsRepository.POLICY_DATE, change.policyDate(), null);
        }
        if (change.periodNumberingFrom() != null) {
            repository.set(change.sheetId(), SettingsRepository.PERIOD_NUMBERING_FROM, change.periodNumberingFrom());
            record(audit, change, SettingsRepository.PERIOD_NUMBERING_FROM, change.periodNumberingFrom(), null);
        }
        if (change.entryDate() != null) {
            repository.set(change.sheetId(), SettingsRepository.ENTRY_DATE, change.entryDate());
            record(audit, change, SettingsRepository.ENTRY_DATE, change.entryDate(), null);
        }
        if (change.cap() != null) {
            dated(change, repository, audit, today, SettingsRepository.CAP, change.cap());
        }
        if (change.proofThreshold() != null) {
            dated(change, repository, audit, today, SettingsRepository.PROOF_THRESHOLD, change.proofThreshold());
        }
        if (change.noteThreshold() != null) {
            dated(change, repository, audit, today, SettingsRepository.NOTE_THRESHOLD, change.noteThreshold());
        }
        if (change.reviewThreshold() != null) {
            dated(change, repository, audit, today, SettingsRepository.REVIEW_THRESHOLD, change.reviewThreshold());
        }
        if (change.rounding() != null) {
            dated(change, repository, audit, today, SettingsRepository.ROUNDING, change.rounding());
        }
        if (change.graceDays() != null) {
            repository.set(change.sheetId(), SettingsRepository.GRACE_DAYS, change.graceDays());
            record(audit, change, SettingsRepository.GRACE_DAYS, change.graceDays(), null);
        }
        if (change.escalateAfter() != null) {
            repository.set(change.sheetId(), SettingsRepository.ESCALATE_AFTER, change.escalateAfter());
            record(audit, change, SettingsRepository.ESCALATE_AFTER, change.escalateAfter(), null);
        }
        if (change.reviewSla() != null) {
            repository.set(change.sheetId(), SettingsRepository.REVIEW_SLA, change.reviewSla());
            record(audit, change, SettingsRepository.REVIEW_SLA, change.reviewSla(), null);
        }
        if (change.pendingSla() != null) {
            repository.set(change.sheetId(), SettingsRepository.PENDING_SLA, change.pendingSla());
            record(audit, change, SettingsRepository.PENDING_SLA, change.pendingSla(), null);
        }
        if (change.scoreMid() != null) {
            repository.set(change.sheetId(), SettingsRepository.SCORE_MID, change.scoreMid());
            record(audit, change, SettingsRepository.SCORE_MID, change.scoreMid(), null);
        }
        if (change.scoreHigh() != null) {
            repository.set(change.sheetId(), SettingsRepository.SCORE_HIGH, change.scoreHigh());
            record(audit, change, SettingsRepository.SCORE_HIGH, change.scoreHigh(), null);
        }
        if (change.scoreLog() != null) {
            repository.set(change.sheetId(), SettingsRepository.SCORE_LOG, change.scoreLog());
            record(audit, change, SettingsRepository.SCORE_LOG, change.scoreLog(), null);
        }
        if (change.maxOpen() != null) {
            repository.set(change.sheetId(), SettingsRepository.MAX_OPEN, change.maxOpen());
            record(audit, change, SettingsRepository.MAX_OPEN, change.maxOpen(), null);
        }
        if (change.proofKinds() != null) {
            repository.set(change.sheetId(), SettingsRepository.PROOF_KINDS, change.proofKinds());
            record(audit, change, SettingsRepository.PROOF_KINDS, change.proofKinds(), null);
        }
        if (change.defaultGrade() != null) {
            repository.set(change.sheetId(), SettingsRepository.DEFAULT_GRADE, change.defaultGrade());
            record(audit, change, SettingsRepository.DEFAULT_GRADE, change.defaultGrade(), null);
        }
        if (change.pot() != null) {
            repository.set(change.sheetId(), SettingsRepository.POT, change.pot());
            record(audit, change, SettingsRepository.POT, change.pot(), null);
        }
        if (change.alertThreshold() != null) {
            repository.set(change.sheetId(), SettingsRepository.ALERT_THRESHOLD, change.alertThreshold());
            record(audit, change, SettingsRepository.ALERT_THRESHOLD, change.alertThreshold(), null);
        }
        if (change.parent() != null) {
            repository.set(change.sheetId(), SettingsRepository.PARENT, change.parent());
            record(audit, change, SettingsRepository.PARENT, change.parent(), null);
        }
        if (change.fiscalStartMonth() != null) {
            repository.set(change.sheetId(), SettingsRepository.FISCAL_START_MONTH, change.fiscalStartMonth());
            record(audit, change, SettingsRepository.FISCAL_START_MONTH, change.fiscalStartMonth(), null);
        }
        if (change.perms() != null) {
            for (String action : SettingsRepository.PERM_ACTIONS) {
                String roles = change.perms().get(action);
                if (roles != null) {
                    String key = SettingsRepository.permKey(action);
                    repository.set(change.sheetId(), key, roles);
                    record(audit, change, key, roles, null);
                }
            }
        }
        rollup.record(change.sheetId(), change.user(), before);
    }

    private static void dated(SettingsChange change, SettingsRepository repository, Audit audit, LocalDate today,
            String key, String value) {
        LocalDate given = change.from() == null ? null : change.from().get(key);
        LocalDate from = given != null ? given : today;
        repository.setFrom(change.sheetId(), key, from, value);
        if (SettingsRepository.isPolicy(key)) {
            repository.addPolicyVersion(change.sheetId(), key, from, value);
        }
        record(audit, change, key, value, given);
    }

    private static void record(Audit audit, SettingsChange change, String key, String value, LocalDate from) {
        audit.record("SETTING_CHANGED sheet=" + change.sheetId() + " by=" + change.user()
                + " key=" + key + " value=" + value + (from == null ? "" : " from=" + from));
    }
}
