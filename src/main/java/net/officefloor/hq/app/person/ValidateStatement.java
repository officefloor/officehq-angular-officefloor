package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a request to take a statement on a sheet that exists. */
public class ValidateStatement {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody StatementRequest request, SettingsRepository settings,
            SheetRepository sheets, Out<StatementChange> out) throws InvalidPersonException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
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
        LocalDate asOf = null;
        if (request.asOf() != null && !request.asOf().isBlank()) {
            try {
                asOf = LocalDate.parse(request.asOf().trim());
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("The statement date must be a date (yyyy-mm-dd)");
            }
            LocalDate today = sheets.find(id).orElseThrow().today();
            if (asOf.isAfter(today)) {
                throw new InvalidPersonException("A statement cannot be taken as of " + asOf + ", after the sheet's today " + today);
            }
        }
        out.set(new StatementChange(id, request.user().trim(), asOf));
    }
}
