package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Store the holiday and record it. */
public class ApplyHoliday {
    public void apply(@Val HolidayChange change, SettingsRepository repository, Audit audit) {
        repository.addHoliday(change.sheetId(), change.date());
        audit.record("HOLIDAY_ADDED sheet=" + change.sheetId() + " by=" + change.user() + " date=" + change.date());
    }
}
