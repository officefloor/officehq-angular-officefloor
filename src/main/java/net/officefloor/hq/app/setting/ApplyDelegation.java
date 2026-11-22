package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Store the delegation and record it. */
public class ApplyDelegation {
    public void apply(@Val DelegationChange change, SettingsRepository repository, Audit audit) {
        repository.addDelegation(change.sheetId(), change.user(), change.name(), change.from(), change.to());
        audit.record("DELEGATED sheet=" + change.sheetId() + " by=" + change.user()
                + " user=" + change.name() + " from=" + change.from() + " to=" + change.to());
    }
}
