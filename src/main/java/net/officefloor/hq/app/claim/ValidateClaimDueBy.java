package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.setting.Role;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a setting of a claim's due-by on a sheet that exists, by a steward. */
public class ValidateClaimDueBy {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ClaimDueByRequest request,
            SettingsRepository settings, SheetRepository sheets, Out<ClaimDueByChange> out) throws InvalidClaimException {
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
            throw new InvalidClaimException("Only a steward can set a claim's due-by");
        }
        String raw = request.dueBy() == null ? "" : request.dueBy().trim();
        if (raw.isEmpty()) {
            throw new InvalidClaimException("Pick the new due-by for the claim");
        }
        LocalDate date;
        try {
            date = LocalDate.parse(raw);
        } catch (DateTimeParseException e) {
            throw new InvalidClaimException("The new due-by must be yyyy-mm-dd");
        }
        out.set(new ClaimDueByChange(id, user, date));
    }
}
