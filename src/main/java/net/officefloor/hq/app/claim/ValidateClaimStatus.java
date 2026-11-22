package net.officefloor.hq.app.claim;

import java.util.Locale;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a change of a claim's status on a sheet that exists. */
public class ValidateClaimStatus {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ClaimStatusRequest request, SettingsRepository settings,
            SheetRepository sheets, Out<ClaimStatusChange> out) throws InvalidClaimException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidClaimException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidClaimException("Sign in first");
        }
        if (settings.isViewer(sheetId, request.user())) {
            throw new InvalidClaimException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(sheetId)) {
            throw new InvalidClaimException(SettingsRepository.ARCHIVED_REFUSED);
        }
        ClaimStatus.Action action;
        try {
            action = ClaimStatus.Action.valueOf(
                    (request.action() == null ? "" : request.action().trim()).toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidClaimException("The action must be open, settle, void, approve, reject, delete, restore or review");
        }
        String reason = null;
        if (action == ClaimStatus.Action.REJECT) {
            reason = request.reason() == null ? "" : request.reason().trim();
            if (reason.isEmpty()) {
                throw new InvalidClaimException("Give a reason to reject the claim");
            }
            if (reason.length() > 1000) {
                throw new InvalidClaimException("A reason is at most 1000 characters");
            }
        }
        if (action == ClaimStatus.Action.VOID) {
            // A void's reason is checked against the sheet's list when the claim is voided; blank is none.
            String chosen = request.reason() == null ? "" : request.reason().trim();
            reason = chosen.isEmpty() ? null : chosen;
        }
        out.set(new ClaimStatusChange(id, request.user().trim(), action, reason));
    }
}
