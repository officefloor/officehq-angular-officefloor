package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores the sheet's floor. */
public class SaveFloor {
    public void save(@Val Floor floor, @Val Sheet sheet, SettingsRepository repository) {
        repository.setFloor(sheet.id(), floor.cents());
    }
}
