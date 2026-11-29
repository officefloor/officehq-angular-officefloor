package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks a reminder before anything is written: not a viewer, a signed-in user and a loaded sheet. */
public class ValidateRemind {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody RemindRequest request,
            net.officefloor.hq.app.setting.SettingRepository viewerRoles, ClaimRepository repository,
            Out<ValidRemind> body) throws InvalidClaimException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(viewerRoles, sheetId, request == null ? null : request.user(), InvalidClaimException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidClaimException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidClaimException("Load the sheet first.");
        }
        body.set(new ValidRemind(id, by, repository.today(id)));
    }
}
