package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Adds the validated holiday to the sheet's list (creating the sheet when never loaded) and publishes the sheet;
 * refused when the date is already on the list. The sheet's row is locked first, so two users adding the same date
 * at once cannot both pass the check. Existing claims' due-bys are left as they were fixed.
 */
public class ApplyHoliday {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidHoliday holiday,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, InvalidHolidayException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        if (repository.holidays(id).contains(holiday.date())) {
            throw new InvalidHolidayException(holiday.date() + " is already a holiday");
        }
        repository.addHoliday(id, holiday.date());
        audit.holidayAdded(id, user, holiday.date());
        sheet.set(repository.find(id));
    }
}
