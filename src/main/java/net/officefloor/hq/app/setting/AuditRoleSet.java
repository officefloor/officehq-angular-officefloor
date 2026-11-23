package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the role assigned in the audit file (once the change is written). */
public class AuditRoleSet {

    public void audit(@Val RoleInput input, @Val Sheet sheet, SheetRoleRepository repository, Audit audit,
            HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        audit.change("ROLE_SET", sheet.getId(), Audit.user(http), "user=" + input.user(), "role=" + input.role());
    }
}
