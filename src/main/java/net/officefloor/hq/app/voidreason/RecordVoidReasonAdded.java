package net.officefloor.hq.app.voidreason;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the void reason just added (VOID_REASON_ADDED); the reason goes on to the next step. */
public class RecordVoidReasonAdded {
    public VoidReason record(@Parameter VoidReason reason, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("VOID_REASON_ADDED", reason.sheetId(), AuditLine.user(request),
                "reason=" + reason.reason()));
        return reason;
    }
}
