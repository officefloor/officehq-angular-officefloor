package net.officefloor.hq.app.holiday;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Adds the holiday to the sheet; refuses (writing nothing) a date already on its list. The holiday goes on. */
public class SaveHoliday {
    public Holiday save(@Val ValidHoliday request, @Val Sheet sheet, HolidayRepository repository)
            throws InvalidHolidayException {
        if (!repository.add(sheet.id(), request.date())) {
            throw new InvalidHolidayException(request.date() + " is already a holiday on the sheet.");
        }
        return new Holiday(sheet.id(), request.date());
    }
}
