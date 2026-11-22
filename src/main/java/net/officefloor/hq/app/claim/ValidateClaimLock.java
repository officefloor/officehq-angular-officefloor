package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate opening (locking) or closing (releasing) a claim's editor on a sheet that exists. */
public class ValidateClaimLock {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ClaimLockRequest request, SettingsRepository settings,
            SheetRepository sheets, Out<ClaimLockChange> out) throws InvalidClaimException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidClaimException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidClaimException("Sign in first");
        }
        out.set(new ClaimLockChange(id, request.user().trim()));
    }
}
