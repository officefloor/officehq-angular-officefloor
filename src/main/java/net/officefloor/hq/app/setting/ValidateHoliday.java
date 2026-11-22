package net.officefloor.hq.app.setting;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a holiday for a sheet that exists: a date (yyyy-mm-dd) not already on its list. */
public class ValidateHoliday {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody HolidayRequest request,
            SettingsRepository settings, SheetRepository sheets, Out<HolidayChange> out) throws InvalidSettingException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidSettingException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidSettingException("Sign in first");
        }
        String user = request.user().trim();
        if (settings.isArchived(id)) {
            throw new InvalidSettingException(SettingsRepository.ARCHIVED_REFUSED);
        }
        if (settings.isViewer(id, user)) {
            throw new InvalidSettingException(SettingsRepository.VIEWER_REFUSED);
        }
        String raw = request.date() == null ? "" : request.date().trim();
        LocalDate date;
        try {
            date = LocalDate.parse(raw);
        } catch (DateTimeParseException e) {
            throw new InvalidSettingException("A holiday must be a date (yyyy-mm-dd)");
        }
        if (settings.holidays(id).contains(date)) {
            throw new InvalidSettingException(date + " is already a holiday");
        }
        out.set(new HolidayChange(id, user, date));
    }
}
