package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores the sheet's alert threshold (blank: off). */
public class SaveAlertThreshold {
    public void save(@Val AlertThreshold threshold, @Val Sheet sheet, SettingsRepository repository) {
        repository.setAlertThreshold(sheet.id(), threshold.cents());
    }
}
