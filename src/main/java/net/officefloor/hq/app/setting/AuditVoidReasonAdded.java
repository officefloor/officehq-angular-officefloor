package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the void reason in the audit file (once it is written). */
public class AuditVoidReasonAdded {

    public void audit(@Val VoidReason reason, @Val Sheet sheet, HttpServletRequest http, Audit audit) {
        audit.change("VOID_REASON_ADDED", sheet.getId(), Audit.user(http), "reason=" + reason.reason());
    }
}
