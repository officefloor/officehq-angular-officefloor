package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a request to hold a person on a sheet that exists: from a date (blank: the sheet's today) to an optional date. */
public class ValidateHold {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody HoldRequest request, SettingsRepository settings,
            SheetRepository sheets, Out<HoldChange> out) throws InvalidPersonException {
        String id = sheetId == null ? "" : sheetId.trim();
        Sheet sheet = id.isEmpty() ? null : sheets.find(id).orElse(null);
        if (sheet == null) {
            throw new InvalidPersonException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidPersonException("Sign in first");
        }
        if (settings.isViewer(sheetId, request.user())) {
            throw new InvalidPersonException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(sheetId)) {
            throw new InvalidPersonException(SettingsRepository.ARCHIVED_REFUSED);
        }
        out.set(check(id, request.user().trim(), request.from(), request.to(), sheets));
    }

    /** The hold's dates by the row hold's rules: from blank or a date (blank: the sheet's today), to blank or a date not before it. */
    static HoldChange check(String sheetId, String user, String rawFrom, String rawTo, SheetRepository sheets)
            throws InvalidPersonException {
        LocalDate from = date(rawFrom, "The hold's from-date must be yyyy-mm-dd");
        if (from == null) {
            from = sheets.find(sheetId).orElseThrow().today();
        }
        LocalDate to = date(rawTo, "The hold's to-date must be yyyy-mm-dd");
        if (to != null && to.isBefore(from)) {
            throw new InvalidPersonException("The hold's to-date must not be before its from-date");
        }
        return new HoldChange(sheetId, user, from, to);
    }

    private static LocalDate date(String value, String message) throws InvalidPersonException {
        String raw = value == null ? "" : value.trim();
        if (raw.isEmpty()) {
            return null;
        }
        if (!raw.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
            throw new InvalidPersonException(message);
        }
        try {
            return LocalDate.parse(raw);
        } catch (DateTimeParseException e) {
            throw new InvalidPersonException(message);
        }
    }
}
