package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Records, from its from-date (the sheet's today when none is given), the sheet's floor. */
public class SaveFloor {
    public void save(@Val Floor floor, @Val Sheet sheet, @Val SettingFrom from, SettingsRepository repository) {
        repository.setFloor(sheet.id(), from.on(sheet), floor.cents());
    }
}
