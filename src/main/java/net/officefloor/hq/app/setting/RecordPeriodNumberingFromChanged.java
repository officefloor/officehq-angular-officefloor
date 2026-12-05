package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Audits the period numbering from-date just saved (SETTING_CHANGED key=period-numbering-from value=<date>, blank when off). */
public class RecordPeriodNumberingFromChanged {
    public void record(@Val PeriodNumberingFrom from, @Val Sheet sheet, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("SETTING_CHANGED", sheet.id(), AuditLine.user(request),
                "key=period-numbering-from", "value=" + (from.date() == null ? "" : from.date().toString())));
    }
}
