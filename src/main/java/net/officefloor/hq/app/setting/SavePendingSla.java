package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores the sheet's pending SLA (blank: none). */
public class SavePendingSla {
    public void save(@Val PendingSla days, @Val Sheet sheet, SettingsRepository repository) {
        repository.setPendingSla(sheet.id(), days.days());
    }
}
