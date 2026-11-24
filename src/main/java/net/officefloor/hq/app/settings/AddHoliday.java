package net.officefloor.hq.app.settings;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/holidays: add a date to the sheet's holidays (a date already on the
 *  list is refused); returns the sheet's holidays. Existing claims' due-by dates are left as they are. */
public class AddHoliday {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody HolidayRequest request,
            SheetStore sheets, SettingsStore settings, HolidayStore store, Audit audit,
            ObjectResponse<List<String>> response) throws InvalidSettingException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String text = request == null || request.date() == null ? "" : request.date().trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidSettingException("Sign in first.");
        if (settings.viewer(sheet, user)) throw new InvalidSettingException(Role.VIEWER_REFUSED);
        if (settings.archived(sheet)) throw new InvalidSettingException(Role.ARCHIVED_REFUSED);
        if (sheets.today(sheet) == null) throw new InvalidSettingException("Load the sheet first.");
        if (text.isEmpty()) throw new InvalidSettingException("Enter a holiday as yyyy-mm-dd.");
        LocalDate date;
        try {
            date = LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSettingException("Enter a holiday as yyyy-mm-dd.");
        }
        if (!store.add(sheet, date, user)) throw new InvalidSettingException(date + " is already a holiday.");
        audit.change("HOLIDAY_ADDED", sheet, user, "date=" + date);
        response.send(store.list(sheet));
    }
}
