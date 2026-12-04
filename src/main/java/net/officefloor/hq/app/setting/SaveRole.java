package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Assigns the role to the user name on the sheet; the role goes on. */
public class SaveRole {
    public RoleResponse save(@Val RoleResponse role, @Val Sheet sheet, SettingsRepository repository) {
        repository.setRole(sheet.id(), role.user(), role.role());
        return role;
    }
}
