package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a bulk move of claims to another person on a sheet that exists. */
public class ValidateBulkReassign {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody BulkReassignRequest request,
            SettingsRepository settings, SheetRepository sheets, Out<BulkReassignChange> out)
            throws InvalidClaimException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidClaimException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidClaimException("Sign in first");
        }
        if (settings.isViewer(id, request.user())) {
            throw new InvalidClaimException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(id)) {
            throw new InvalidClaimException(SettingsRepository.ARCHIVED_REFUSED);
        }
        long personId;
        try {
            personId = Long.parseLong(request.personId() == null ? "" : request.personId().trim());
        } catch (NumberFormatException e) {
            throw new InvalidClaimException("Choose the person to move the claims to");
        }
        List<String> ids = request.claimIds() == null ? List.of() : request.claimIds();
        out.set(new BulkReassignChange(id, request.user().trim(), personId, ids));
    }
}
