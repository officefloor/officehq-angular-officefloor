package net.officefloor.hq.app.setting;

import net.officefloor.plugin.variable.Val;

/** Stores the user name's role on the sheet, replacing any it had. */
public class SaveRole {
    public void save(@Val ValidRole role, SettingRepository repository) {
        repository.setRole(role.sheetId(), role.user(), role.role(), role.by());
    }
}
