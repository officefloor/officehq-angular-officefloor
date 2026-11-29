package net.officefloor.hq.app.holiday;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the added holiday in the audit file, once every rule has let it through. */
public class RecordHolidayAdded {
    public void record(@Val ValidHoliday holiday, Audit audit) {
        audit.record("HOLIDAY_ADDED sheet=" + holiday.sheetId() + " by=" + holiday.user() + " date=" + holiday.date());
    }
}
