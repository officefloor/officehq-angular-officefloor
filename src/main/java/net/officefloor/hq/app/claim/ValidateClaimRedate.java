package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.setting.Role;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a re-dating of a claim on a sheet that exists, by a steward. */
public class ValidateClaimRedate {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ClaimRedateRequest request,
            SettingsRepository settings, SheetRepository sheets, Out<ClaimRedateChange> out) throws InvalidClaimException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidClaimException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidClaimException("Sign in first");
        }
        String user = request.user().trim();
        if (settings.isViewer(id, user)) {
            throw new InvalidClaimException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(id)) {
            throw new InvalidClaimException(SettingsRepository.ARCHIVED_REFUSED);
        }
        if (settings.roleOf(id, user) != Role.STEWARD) {
            throw new InvalidClaimException("Only a steward can re-date a claim");
        }
        String raw = request.date() == null ? "" : request.date().trim();
        if (raw.isEmpty()) {
            throw new InvalidClaimException("Pick the new date for the claim");
        }
        LocalDate date;
        try {
            date = LocalDate.parse(raw);
        } catch (DateTimeParseException e) {
            throw new InvalidClaimException("The new date must be yyyy-mm-dd");
        }
        out.set(new ClaimRedateChange(id, user, date));
    }
}
