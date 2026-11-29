package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a bulk move before anything is written: a loaded sheet, a signed-in user, at least one claim and
 * a person on the sheet to move them to. Who may move a claim is decided per claim, as for one claim.
 */
public class ValidateBulkReassign {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody BulkReassignRequest request,
            ClaimRepository repository, Out<ValidBulkReassign> body) throws InvalidClaimException {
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
            throw new InvalidClaimException("Select the claims to move.");
        }
        if (request.personId() == null || !repository.personOnSheet(id, request.personId())) {
            throw new InvalidClaimException("Choose a person on this sheet to move the claims to.");
        }
        body.set(new ValidBulkReassign(id, by, new ArrayList<>(ids), request.personId()));
    }
}
