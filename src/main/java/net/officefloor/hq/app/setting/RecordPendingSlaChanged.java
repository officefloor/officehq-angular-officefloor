package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Audits the pending SLA just saved (SETTING_CHANGED key=pending-sla value=<days>, blank for none). */
public class RecordPendingSlaChanged {
    public void record(@Val PendingSla days, @Val Sheet sheet, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("SETTING_CHANGED", sheet.id(), AuditLine.user(request),
                "key=pending-sla", "value=" + (days.days() == null ? "" : days.days().toString())));
    }
}
