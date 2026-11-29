package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the set role in the audit file, once every rule has let it through. */
public class RecordRoleSet {
    public void record(@Val ValidRole role, Audit audit) {
        audit.record("ROLE_SET sheet=" + role.sheetId() + " by=" + role.by() + " user=" + role.user()
                + " role=" + role.role());
    }
}
