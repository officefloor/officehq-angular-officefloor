package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the delegation in the audit file, once every rule has let it through. */
public class RecordDelegated {
    public void record(@Val ValidDelegation d, Audit audit) {
        audit.record("DELEGATED sheet=" + d.sheetId() + " by=" + d.by() + " user=" + d.user() + " from=" + d.from()
                + " to=" + d.to());
    }
}
