package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Store the settings and record each one saved. */
public class ApplySettings {
    public void apply(@Val SettingsChange change, SettingsRepository repository, Audit audit) {
        repository.set(change.sheetId(), SettingsRepository.CLERK_LIMIT, change.clerkLimit());
        audit.record("SETTING_CHANGED sheet=" + change.sheetId() + " by=" + change.user()
                + " key=" + SettingsRepository.CLERK_LIMIT + " value=" + change.clerkLimit());
    }
}
