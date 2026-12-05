package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores the sheet's grace days (blank: off). */
public class SaveGraceDays {
    public void save(@Val GraceDays days, @Val Sheet sheet, SettingsRepository repository) {
        repository.setGraceDays(sheet.id(), days.days());
    }
}
