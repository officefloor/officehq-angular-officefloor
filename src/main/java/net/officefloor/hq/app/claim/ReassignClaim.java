package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * PUT /api/sheets/{sheetId}/claims/{claimId}/person: a user whose role may reassign (by the permission
 * matrix; a steward by default) moves a DRAFT, OPEN or PENDING claim
 * to another person on the sheet. It keeps its date but, when numbered, takes the next number in
 * its sequence (the old one is never reused), loses any figure a statement bound
 * it to (live again until its new person's next statement) and is listed as its new person's newest
 * claim. SETTLED and VOID claims cannot move.
 */
public class ReassignClaim {
    public void reassign(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimReassignRequest request, ClaimStore store, PersonStore people, PeriodStore periods,
            SettingsStore settings, Audit audit, Rollup rollup, ObjectResponse<Claim> response)
            throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidClaimException("Sign in first.");
        long id;
        try {
            id = Long.parseLong(claimId == null ? "" : claimId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidClaimException("No such claim on this sheet.");
        }
        Claim saved = ClaimReassigner.reassign(sheet, user, id, request.personId(), false, store, people, periods,
                settings, audit, rollup);
        response.send(saved);
    }
}
