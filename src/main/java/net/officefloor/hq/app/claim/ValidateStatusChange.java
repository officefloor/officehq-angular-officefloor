package net.officefloor.hq.app.claim;

import java.util.Locale;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks a status change before anything is written: a loaded sheet, a signed-in user, a known action. */
public class ValidateStatusChange {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody StatusChangeRequest request,
            ClaimRepository repository, Out<ValidStatusChange> body) throws InvalidClaimException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String action = request == null || request.action() == null ? "" : request.action().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidClaimException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidClaimException("Load the sheet first.");
        }
        ClaimStatus.Action parsed;
        try {
            parsed = ClaimStatus.Action.valueOf(action.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidClaimException("Choose open, settle or void.");
        }
        body.set(new ValidStatusChange(id, by, parsed));
    }
}
