package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the saved setting in the audit file, once every rule has let it through. */
public class RecordSettingChanged {
    public void record(@Val ValidSettings settings, Audit audit) {
        audit.record("SETTING_CHANGED sheet=" + settings.sheetId() + " by=" + settings.by() + " key="
                + SettingRepository.CLERK_LIMIT + " value=" + (settings.clerkLimit() == null ? "" : settings.clerkLimit()));
    }
}
