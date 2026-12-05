package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Records, from its from-date (the sheet's today when none is given), the sheet's clerk limit. */
public class SaveClerkLimit {
    public void save(@Val ClerkLimit limit, @Val Sheet sheet, @Val SettingFrom from, SettingsRepository repository) {
        repository.setClerkLimit(sheet.id(), from.on(sheet), limit.cents());
    }
}
