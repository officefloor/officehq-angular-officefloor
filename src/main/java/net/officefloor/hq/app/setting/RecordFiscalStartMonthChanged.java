package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Audits the fiscal year start month just saved (SETTING_CHANGED key=fiscal-start-month value=<month>). */
public class RecordFiscalStartMonthChanged {
    public void record(@Val FiscalStartMonth month, @Val Sheet sheet, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("SETTING_CHANGED", sheet.id(), AuditLine.user(request),
                "key=fiscal-start-month", "value=" + month.month()));
    }
}
