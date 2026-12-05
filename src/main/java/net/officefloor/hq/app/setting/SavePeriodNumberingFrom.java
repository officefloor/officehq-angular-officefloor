package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores the date the sheet's period numbering is on from (blank: off). */
public class SavePeriodNumberingFrom {
    public void save(@Val PeriodNumberingFrom from, @Val Sheet sheet, SettingsRepository repository) {
        repository.setPeriodNumberingFrom(sheet.id(), from.date());
    }
}
