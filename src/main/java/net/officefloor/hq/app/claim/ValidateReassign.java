package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a move of a claim before anything is written: a loaded sheet, a signed-in user whose role may reassign (the sheet's permission matrix), and a
 * person on the sheet to move it to.
 */
public class ValidateReassign {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ReassignRequest request, net.officefloor.hq.app.setting.SettingRepository viewerRoles,
            ClaimRepository repository, SettingRepository settings, Out<ValidReassign> body)
            throws InvalidClaimException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(viewerRoles, sheetId, request == null ? null : request.user(), InvalidClaimException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidClaimException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidClaimException("Load the sheet first.");
        }
        if (!settings.allows(id, by, "reassign")) {
            throw new InvalidClaimException(settings.refusal(id, "reassign", "move a claim to another person"));
        }
        if (request.personId() == null || !repository.personOnSheet(id, request.personId())) {
            throw new InvalidClaimException("Choose a person on this sheet to move the claim to.");
        }
        body.set(new ValidReassign(id, by, request.personId()));
    }
}
