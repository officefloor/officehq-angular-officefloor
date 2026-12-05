package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Records, from its from-date (the sheet's today when none is given), the sheet's cap. */
public class SaveCap {
    public void save(@Val Cap cap, @Val Sheet sheet, @Val SettingFrom from, SettingsRepository repository) {
        repository.setCap(sheet.id(), from.on(sheet), cap.cents());
    }
}
