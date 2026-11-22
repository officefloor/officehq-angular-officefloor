package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Store the user's role and record it. */
public class ApplyRole {
    public void apply(@Val RoleChange change, SettingsRepository repository, Audit audit) {
        repository.setRole(change.sheetId(), change.name(), change.role());
        audit.record("ROLE_SET sheet=" + change.sheetId() + " by=" + change.user()
                + " user=" + change.name() + " role=" + change.role().label());
    }
}
