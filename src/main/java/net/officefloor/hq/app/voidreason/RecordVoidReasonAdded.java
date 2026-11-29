package net.officefloor.hq.app.voidreason;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the added void reason in the audit file, once every rule has let it through. */
public class RecordVoidReasonAdded {
    public void record(@Val ValidVoidReason reason, Audit audit) {
        audit.record("VOID_REASON_ADDED sheet=" + reason.sheetId() + " by=" + reason.user() + " reason=" + reason.reason());
    }
}
