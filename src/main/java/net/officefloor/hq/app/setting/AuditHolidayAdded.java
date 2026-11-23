package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the holiday in the audit file (once it is written). */
public class AuditHolidayAdded {

    public void audit(@Val Holiday holiday, @Val Sheet sheet, HttpServletRequest http, Audit audit) {
        audit.change("HOLIDAY_ADDED", sheet.getId(), Audit.user(http), "date=" + holiday.date());
    }
}
