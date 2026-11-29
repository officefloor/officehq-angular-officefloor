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
                    + (settings.clerkLimit() == null ? "" : settings.clerkLimit()));
        }
        if (settings.setFloor()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.FLOOR + " value=" + settings.floor());
        }
        if (settings.setTerms()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.TERMS + " value=" + settings.terms());
        }
        settings.gradeTerms().forEach((grade, days) -> audit.record("SETTING_CHANGED sheet=" + settings.sheetId()
                + " by=" + settings.by() + " key=" + SettingRepository.gradeTermsKey(grade) + " value=" + days));
        if (settings.setLatePct()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.LATE_PCT + " value=" + settings.latePct());
        }
        if (settings.setPolicyDate()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.POLICY_DATE + " value=" + settings.policyDate());
        }
        if (settings.setPeriodNumberingFrom()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.PERIOD_NUMBERING_FROM + " value=" + settings.periodNumberingFrom());
        }
        if (settings.setCap()) {
            audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                    + SettingRepository.CAP + " value=" + (settings.cap() == null ? "" : settings.cap()));
        }
        rollup.record(settings.sheetId(), settings.by());
    }
}
