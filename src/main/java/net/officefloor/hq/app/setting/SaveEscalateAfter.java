package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores the sheet's escalation gap (blank: off). */
public class SaveEscalateAfter {
    public void save(@Val EscalateAfter days, @Val Sheet sheet, SettingsRepository repository) {
        repository.setEscalateAfter(sheet.id(), days.days());
    }
}
