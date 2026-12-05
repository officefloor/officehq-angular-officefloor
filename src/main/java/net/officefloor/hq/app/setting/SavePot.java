package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores the sheet's pot (blank: none). */
public class SavePot {
    public void save(@Val Pot pot, @Val Sheet sheet, SettingsRepository repository) {
        repository.setPot(sheet.id(), pot.cents());
    }
}
