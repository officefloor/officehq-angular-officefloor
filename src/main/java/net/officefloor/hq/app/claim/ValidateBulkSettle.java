package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks a bulk settle before anything is written: a loaded sheet, a signed-in user, at least one claim. */
public class ValidateBulkSettle {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody BulkOpenRequest request,
            ClaimRepository repository, Out<ValidBulkSettle> body) throws InvalidClaimException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidClaimException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidClaimException("Load the sheet first.");
        }
        LinkedHashSet<Long> ids = new LinkedHashSet<>();
        if (request.claimIds() != null) {
            for (Long claimId : request.claimIds()) {
                if (claimId != null) ids.add(claimId);
            }
        }
        if (ids.isEmpty()) {
            throw new InvalidClaimException("Select the claims to settle.");
        }
        body.set(new ValidBulkSettle(id, by, new ArrayList<>(ids)));
    }
}
