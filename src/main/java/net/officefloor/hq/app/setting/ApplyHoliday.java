package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/** Put the holiday on the sheet's list; a date already on it is refused. Due-by dates already fixed
 *  are left as they are. */
public class ApplyHoliday {

    public void apply(@Val Holiday holiday, @Val Sheet sheet, SheetRepository sheets) throws InvalidSettingException {
        if (!sheet.addHoliday(holiday.date())) {
            throw new InvalidSettingException(holiday.date() + " is already a holiday.");
        }
        sheets.saveAndFlush(sheet); // a date added at once by another user fails here, before anything is audited
    }
}
