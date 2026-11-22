package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.variable.Val;

/** Store the settings and record each one saved, then whatever figures the floor or the cap moved. */
public class ApplySettings {
    public void apply(@Val SettingsChange change, SettingsRepository repository, Audit audit, Rollup rollup) {
        Rollup.Snapshot before = rollup.snapshot(change.sheetId());
        if (change.clerkLimit() != null) {
            repository.set(change.sheetId(), SettingsRepository.CLERK_LIMIT, change.clerkLimit());
            record(audit, change, SettingsRepository.CLERK_LIMIT, change.clerkLimit());
        }
        if (change.floor() != null) {
            repository.set(change.sheetId(), SettingsRepository.FLOOR, change.floor());
            record(audit, change, SettingsRepository.FLOOR, change.floor());
        }
        if (change.terms() != null) {
            repository.set(change.sheetId(), SettingsRepository.TERMS, change.terms());
            record(audit, change, SettingsRepository.TERMS, change.terms());
        }
        if (change.gradeTerms() != null) {
            for (String grade : SettingsRepository.GRADES) {
                String days = change.gradeTerms().get(grade);
                if (days != null) {
                    String key = SettingsRepository.termsKey(grade);
                    repository.set(change.sheetId(), key, days);
                    record(audit, change, key, days);
                }
            }
        }
        if (change.latePct() != null) {
            repository.set(change.sheetId(), SettingsRepository.LATE_PCT, change.latePct());
            record(audit, change, SettingsRepository.LATE_PCT, change.latePct());
        }
        if (change.policyDate() != null) {
            repository.set(change.sheetId(), SettingsRepository.POLICY_DATE, change.policyDate());
            record(audit, change, SettingsRepository.POLICY_DATE, change.policyDate());
        }
        if (change.periodNumberingFrom() != null) {
            repository.set(change.sheetId(), SettingsRepository.PERIOD_NUMBERING_FROM, change.periodNumberingFrom());
            record(audit, change, SettingsRepository.PERIOD_NUMBERING_FROM, change.periodNumberingFrom());
        }
        if (change.cap() != null) {
            repository.set(change.sheetId(), SettingsRepository.CAP, change.cap());
            record(audit, change, SettingsRepository.CAP, change.cap());
        }
        rollup.record(change.sheetId(), change.user(), before);
    }

    private static void record(Audit audit, SettingsChange change, String key, String value) {
        audit.record("SETTING_CHANGED sheet=" + change.sheetId() + " by=" + change.user()
                + " key=" + key + " value=" + value);
    }
}
