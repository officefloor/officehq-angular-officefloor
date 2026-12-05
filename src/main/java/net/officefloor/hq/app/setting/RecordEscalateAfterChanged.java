package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Audits the escalation gap just saved (SETTING_CHANGED key=escalate-after value=<days>, blank when off). */
public class RecordEscalateAfterChanged {
    public void record(@Val EscalateAfter days, @Val Sheet sheet, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("SETTING_CHANGED", sheet.id(), AuditLine.user(request),
                "key=escalate-after", "value=" + (days.days() == null ? "" : days.days().toString())));
    }
}
