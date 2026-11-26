package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Sends the audit lines read for the sheet. */
public class RespondWithAuditView {
    public void respond(@Val AuditView view, ObjectResponse<AuditView> response) {
        response.send(view);
    }
}
