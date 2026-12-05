package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores the sheet's maximum of open claims per person (blank: none). */
public class SaveMaxOpen {
    public void save(@Val MaxOpen max, @Val Sheet sheet, SettingsRepository repository) {
        repository.setMaxOpen(sheet.id(), max.max());
    }
}
