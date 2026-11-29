package net.officefloor.hq.app.holiday;

import net.officefloor.plugin.variable.Val;

/** Stores the new holiday. Existing claims keep their due-by. */
public class SaveHoliday {
    public void save(@Val ValidHoliday holiday, HolidayRepository repository) {
        repository.add(holiday.sheetId(), holiday.date(), holiday.user());
    }
}
