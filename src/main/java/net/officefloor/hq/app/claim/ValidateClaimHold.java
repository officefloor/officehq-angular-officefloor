package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate holding or releasing a claim on a sheet that exists. */
public class ValidateClaimHold {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ClaimHoldRequest request,
            SettingsRepository settings, SheetRepository sheets, Out<ClaimHoldChange> out) throws InvalidClaimException {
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
        out.set(new ClaimHoldChange(id, user));
    }
}
