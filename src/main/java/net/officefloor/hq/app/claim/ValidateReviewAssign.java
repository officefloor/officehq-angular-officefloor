package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a review assignment before anything is written: a signed-in steward (by role or delegation) on a
 * loaded sheet, and a user to assign the review to.
 */
public class ValidateReviewAssign {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ReviewAssignRequest request,
            SettingRepository settings, ClaimRepository repository, Out<ValidReviewAssign> body)
            throws InvalidClaimException {
        ViewerGuard.refuse(settings, sheetId, request == null ? null : request.user(), InvalidClaimException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidClaimException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidClaimException("Load the sheet first.");
        }
        if (!SettingRepository.STEWARD.equals(settings.roleOf(id, by))) {
            throw new InvalidClaimException("Only a steward can assign a claim's review.");
        }
        String assignee = request.assignee() == null ? "" : request.assignee().trim();
        if (assignee.isEmpty()) {
            throw new InvalidClaimException("Enter the user to assign the review to.");
        }
        if (assignee.length() > 200 || assignee.contains(" ")) {
            throw new InvalidClaimException("That is not a user name.");
        }
        body.set(new ValidReviewAssign(id, by, assignee));
    }
}
