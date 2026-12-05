package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Saves an entry of the sheet's permission matrix (blank: back to the standing rule). */
public class SavePermission {
    public void save(@Val Permission permission, @Val Sheet sheet, SettingsRepository repository) {
        repository.setPermission(sheet.id(), permission.action(), permission.roles());
    }
}
