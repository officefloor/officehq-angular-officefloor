package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the delegation in the audit file (once it is written). */
public class AuditDelegated {

    public void audit(@Val Delegation delegation, @Val Sheet sheet, DelegationRepository repository, Audit audit) {
        repository.flush(); // a refused write fails here, before anything is audited
        audit.change("DELEGATED", sheet.getId(), delegation.getDelegator(), "user=" + delegation.getUser(),
                "from=" + delegation.getFromDate(), "to=" + delegation.getToDate());
    }
}
