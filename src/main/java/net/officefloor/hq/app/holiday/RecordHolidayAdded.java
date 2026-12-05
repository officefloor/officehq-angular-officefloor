package net.officefloor.hq.app.holiday;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the holiday just added (HOLIDAY_ADDED); the holiday goes on to the next step. */
public class RecordHolidayAdded {
    public Holiday record(@Parameter Holiday holiday, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("HOLIDAY_ADDED", holiday.sheetId(), AuditLine.user(request),
                "date=" + holiday.date()));
        return holiday;
    }
}
