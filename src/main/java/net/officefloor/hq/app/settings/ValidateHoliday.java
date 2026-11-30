package net.officefloor.hq.app.settings;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import jakarta.validation.Valid;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateHoliday {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid HolidayRequest request, Out<ValidHoliday> body)
            throws InvalidSettingException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String text = request.date() == null ? "" : request.date().trim();
        LocalDate date = null;
        if (!text.isEmpty()) {
            try {
                date = LocalDate.parse(text);
            } catch (DateTimeParseException e) {
                throw new InvalidSettingException("The holiday must be a date (yyyy-mm-dd).");
            }
        }
        body.set(new ValidHoliday(request.user().trim(), date));
    }
}
