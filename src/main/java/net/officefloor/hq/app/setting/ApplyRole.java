package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Assign the role to the user name on the sheet, replacing any role it had. */
public class ApplyRole {

    public void apply(@Val RoleInput input, @Val Sheet sheet, SheetRoleRepository repository) {
        SheetRole role = repository.findBySheetIdAndUser(sheet.getId(), input.user())
                .orElseGet(() -> new SheetRole(sheet.getId(), input.user(), input.role()));
        role.setRole(input.role());
        repository.save(role);
    }
}
