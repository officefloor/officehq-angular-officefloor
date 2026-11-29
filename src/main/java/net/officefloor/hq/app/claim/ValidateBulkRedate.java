package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a bulk re-date before anything is written: a loaded sheet, a signed-in user, at least one claim and
 * a new date as yyyy-mm-dd. Who may re-date a claim is decided per claim, as for one claim.
 */
public class ValidateBulkRedate {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody BulkRedateRequest request,
            ClaimRepository repository, Out<ValidBulkRedate> body) throws InvalidClaimException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String date = request == null || request.date() == null ? "" : request.date().trim();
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
            throw new InvalidClaimException("Select the claims to re-date.");
        }
        LocalDate to;
        try {
            to = LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            throw new InvalidClaimException("Enter the claims' new date as yyyy-mm-dd.");
        }
        body.set(new ValidBulkRedate(id, by, new ArrayList<>(ids), to));
    }
}
