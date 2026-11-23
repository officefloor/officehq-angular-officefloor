package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateSheetToday {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody SheetTodayRequest request, SettingsRepository settings,
            Out<SheetToday> out) throws InvalidSheetRequestException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty()) {
            throw new InvalidSheetRequestException("A sheet id is required");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidSheetRequestException("Sign in first");
        }
        if (settings.isViewer(sheetId, request.user())) {
            throw new InvalidSheetRequestException(SettingsRepository.VIEWER_REFUSED);
        }
        if (!settings.permits(id, "today", request.user().trim())) {
            throw new InvalidSheetRequestException("Your role may not change the sheet's today");
        }
        if (settings.isArchived(sheetId)) {
            throw new InvalidSheetRequestException(SettingsRepository.ARCHIVED_REFUSED);
        }
        String text = request.today() == null ? "" : request.today().trim();
        LocalDate today;
        try {
            today = LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetRequestException("Today must be a date (yyyy-mm-dd)");
        }
        out.set(new SheetToday(id, request.user().trim(), today));
    }
}
