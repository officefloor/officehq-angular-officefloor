package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores the sheet's cap. */
public class SaveCap {
    public void save(@Val Cap cap, @Val Sheet sheet, SettingsRepository repository) {
        repository.setCap(sheet.id(), cap.cents());
    }
}
