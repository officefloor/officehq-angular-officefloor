package net.officefloor.hq.app.setting;

import net.officefloor.plugin.variable.Val;

/** Stores the settings the save changes: the clerk limit (null for none) the floor, the terms and each grade's own terms. */
public class SaveSettings {
    public void save(@Val ValidSettings settings, SettingRepository repository) {
        if (settings.setClerkLimit()) {
            repository.setSetting(settings.sheetId(), SettingRepository.CLERK_LIMIT, settings.clerkLimit(),
                    settings.by());
        }
        if (settings.setFloor()) {
            repository.setSetting(settings.sheetId(), SettingRepository.FLOOR, settings.floor(), settings.by());
        }
        if (settings.setLatePct()) {
            repository.setSetting(settings.sheetId(), SettingRepository.LATE_PCT, settings.latePct(), settings.by());
        }
        if (settings.setPolicyDate()) {
            repository.setSetting(settings.sheetId(), SettingRepository.POLICY_DATE, settings.policyDate(), settings.by());
        }
        if (settings.setPeriodNumberingFrom()) {
            repository.setSetting(settings.sheetId(), SettingRepository.PERIOD_NUMBERING_FROM,
                    settings.periodNumberingFrom(), settings.by());
        }
        if (settings.setTerms()) {
            repository.setSetting(settings.sheetId(), SettingRepository.TERMS, settings.terms(), settings.by());
        }
        if (settings.setCap()) {
            repository.setSetting(settings.sheetId(), SettingRepository.CAP, settings.cap(), settings.by());
        }
        settings.gradeTerms().forEach((grade, days) -> repository.setSetting(settings.sheetId(),
                SettingRepository.gradeTermsKey(grade), days, settings.by()));
    }
}
