package net.officefloor.hq.app.holiday;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks an add of a holiday before anything is written: a signed-in user, a loaded sheet, a date as
 * yyyy-mm-dd not already on the sheet's list. Publishes the checked holiday.
 */
public class ValidateHoliday {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody HolidayRequest request,
            SettingRepository settings, HolidayRepository repository, Out<ValidHoliday> holiday)
            throws InvalidHolidayException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String text = request == null || request.date() == null ? "" : request.date().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidHolidayException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidHolidayException("Load the sheet first.");
        }
        ViewerGuard.refuse(settings, id, by, InvalidHolidayException::new);
        if (text.isEmpty()) {
            throw new InvalidHolidayException("Enter a holiday date.");
        }
        LocalDate date;
        try {
            if (!text.matches("\\d{4}-\\d{2}-\\d{2}")) throw new DateTimeParseException("", text, 0);
            date = LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidHolidayException("Enter a holiday date as yyyy-mm-dd.");
        }
        if (repository.exists(id, date)) {
            throw new InvalidHolidayException("That date is already a holiday.");
        }
        holiday.set(new ValidHoliday(by, id, date));
    }
}
