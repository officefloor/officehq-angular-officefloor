package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Audits the maximum of open claims just saved (SETTING_CHANGED key=max-open value=<n>, blank for none). */
public class RecordMaxOpenChanged {
    public void record(@Val MaxOpen max, @Val Sheet sheet, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("SETTING_CHANGED", sheet.id(), AuditLine.user(request),
                "key=max-open", "value=" + (max.max() == null ? "" : max.max().toString())));
    }
}
