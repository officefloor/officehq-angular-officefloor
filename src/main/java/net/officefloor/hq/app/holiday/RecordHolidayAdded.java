package net.officefloor.hq.app.holiday;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.plugin.variable.Val;

/**
 * Records the added holiday in the audit file, once every rule has let it through, then the figures the
 * change moved (a re-fixed due-by can move a claim's overdue state or late charge).
 */
public class RecordHolidayAdded {
    public void record(@Val ValidHoliday holiday, Audit audit, Rollup rollup) {
        audit.record("HOLIDAY_ADDED sheet=" + holiday.sheetId() + " by=" + holiday.user() + " date=" + holiday.date());
        rollup.record(holiday.sheetId(), holiday.user());
    }
}
