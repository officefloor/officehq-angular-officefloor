package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a comment before anything is written: not a viewer nor an archived sheet, a signed-in user, a
 * loaded sheet, and text that is not empty.
 */
public class ValidateComment {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody CommentRequest request,
            SettingRepository viewerRoles, ClaimRepository repository, Out<ValidComment> body) throws InvalidClaimException {
        ViewerGuard.refuse(viewerRoles, sheetId, request == null ? null : request.user(), InvalidClaimException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidClaimException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidClaimException("Load the sheet first.");
        }
        String text = request.text() == null ? "" : request.text().trim();
        if (text.isEmpty()) {
            throw new InvalidClaimException("Enter the comment.");
        }
        if (text.length() > 2000) {
            throw new InvalidClaimException("A comment is at most 2000 characters.");
        }
        body.set(new ValidComment(id, by, text));
    }
}
