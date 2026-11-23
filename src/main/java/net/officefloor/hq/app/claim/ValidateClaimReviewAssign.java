package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.setting.Role;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a steward assigning a claim for review to a (non-blank) user, on a sheet that exists. */
public class ValidateClaimReviewAssign {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ClaimReviewAssignRequest request,
            SettingsRepository settings, SheetRepository sheets, Out<ClaimReviewAssignChange> out)
            throws InvalidClaimException {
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
            throw new InvalidClaimException("Only a steward can assign a claim for review");
        }
        if (request.assignee() == null || request.assignee().isBlank()) {
            throw new InvalidClaimException("Name the user to assign the review to");
        }
        out.set(new ClaimReviewAssignChange(id, user, request.assignee().trim()));
    }
}
