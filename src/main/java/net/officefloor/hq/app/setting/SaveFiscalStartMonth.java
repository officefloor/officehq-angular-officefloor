package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores the sheet's fiscal year start month. */
public class SaveFiscalStartMonth {
    public void save(@Val FiscalStartMonth month, @Val Sheet sheet, SettingsRepository repository) {
        repository.setFiscalStartMonth(sheet.id(), month.month());
    }
}
