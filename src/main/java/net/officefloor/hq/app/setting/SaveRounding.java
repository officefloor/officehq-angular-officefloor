package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Records, from its from-date (the sheet's today when none is given), the sheet's rounding mode. */
public class SaveRounding {
    public void save(@Val Rounding rounding, @Val Sheet sheet, @Val SettingFrom from, SettingsRepository repository) {
        repository.setRounding(sheet.id(), from.on(sheet), rounding.mode());
    }
}
