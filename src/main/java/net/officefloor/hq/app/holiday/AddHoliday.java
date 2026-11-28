package net.officefloor.hq.app.holiday;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Add a holiday to the sheet. A claim created afterwards whose due-by falls on a holiday is due by the
 * next day that is not one; existing due-by dates stay as they are. A date already on the list is refused.
 */
public class AddHoliday {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody HolidayRequest request,
            SheetRepository sheets, SettingRepository settings, HolidayRepository holidays, Audit audit,
            ObjectResponse<HolidaysResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        settings.refuseViewer(id, by);
        String text = request.date() == null ? "" : request.date().trim();
        LocalDate date;
        try {
            if (!text.matches("\\d{4}-\\d{2}-\\d{2}")) throw new DateTimeParseException(text, text, 0);
            date = LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("Enter the holiday as yyyy-mm-dd.");
        }
        if (holidays.has(id, date)) throw new InvalidSheetException("That date is already a holiday.");
        holidays.add(id, date);
        audit.record("HOLIDAY_ADDED sheet=" + id + " by=" + by + " date=" + date);
        response.send(new HolidaysResponse(holidays.list(id)));
    }
}
