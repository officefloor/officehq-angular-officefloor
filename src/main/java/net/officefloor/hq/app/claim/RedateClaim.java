package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * PUT /api/sheets/{sheetId}/claims/{claimId}/date: a steward re-dates an OPEN or PENDING claim. A user
 * who is not a steward, a claim at another status, a claim whose due-by is in a closed period, a new date
 * after the person's retirement is refused. The due-by stays as it was fixed and a
 * figure bound by a statement stays bound; the claim's period (by its due-by) and number stay as they
 * were. Writes CLAIM_REDATED (the claim's fields as re-dated,
 * then old=&lt;old date&gt; new=&lt;new date&gt;) and the figures that moved.
 */
public class RedateClaim {
    public void redate(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimRedateRequest request, ClaimStore store, PeriodStore periods, PersonStore people,
            Audit audit, Rollup rollup, SettingsStore settings, ObjectResponse<Claim> response)
            throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        String raw = request == null || request.date() == null ? "" : request.date().trim();
        if (user.isEmpty()) throw new InvalidClaimException("Sign in first.");
        long id;
        try {
            id = Long.parseLong(claimId == null ? "" : claimId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidClaimException("No such claim on this sheet.");
        }
        Claim saved = ClaimRedater.redate(sheet, user, id, raw, store, periods, people, audit, rollup, settings);
        response.send(saved);
    }
}
