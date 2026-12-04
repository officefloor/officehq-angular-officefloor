package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores the sheet's clerk limit. */
public class SaveClerkLimit {
    public void save(@Val ClerkLimit limit, @Val Sheet sheet, SettingsRepository repository) {
        repository.setClerkLimit(sheet.id(), limit.cents());
    }
}
