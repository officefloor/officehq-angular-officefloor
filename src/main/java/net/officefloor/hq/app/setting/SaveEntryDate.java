package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores the sheet's entry date (blank: off). */
public class SaveEntryDate {
    public void save(@Val EntryDate from, @Val Sheet sheet, SettingsRepository repository) {
        repository.setEntryDate(sheet.id(), from.date());
    }
}
