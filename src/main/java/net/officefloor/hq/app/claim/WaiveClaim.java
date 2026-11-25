package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/claims/{claimId}/waive: a steward waives an OPEN or PENDING claim's late
 * charge; the claim bears no late charge from then on, whatever its overdue state. Anyone else, a claim
 * in any other status, a claim already waived or an archived sheet is refused and writes nothing; a
 * claim in a closed period may still be waived (its period's fixed figures stay as closed). Writes CLAIM_WAIVED (the claim's fields), then
 * ROLLUP/TOTALS for the figures the waiver moved.
 */
public class WaiveClaim {
    public void waive(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimLockRequest request, ClaimStore store, SettingsStore settings, PeriodStore periods,
            Audit audit, Rollup rollup, ObjectResponse<Claim> response) throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidClaimException("Sign in first.");
        if (settings.archived(sheet)) throw new InvalidClaimException(Role.ARCHIVED_REFUSED);
        if (!Role.STEWARD.equals(settings.role(sheet, user)))
            throw new InvalidClaimException("Only a steward can waive a claim's late charge.");
        long id = UnlockClaim.id(claimId);
        Claim claim = store.find(sheet, id);
        if (claim == null) throw new InvalidClaimException("No such claim on this sheet.");
        if (!"OPEN".equals(claim.status()) && !"PENDING".equals(claim.status()))
            throw new InvalidClaimException("Only an open or pending claim's late charge can be waived.");
        if (claim.waived()) throw new InvalidClaimException("This claim's late charge is already waived.");
        Rollup.Snapshot before = rollup.snapshot(sheet);
        if (!store.waive(sheet, id))
            throw new InvalidClaimException("The claim was changed by someone else; reload the sheet.");
        audit.change("CLAIM_WAIVED", sheet, user, claim.auditFields(store.personName(sheet, claim.personId())));
        rollup.audit(sheet, user, before);
        response.send(store.find(sheet, id));
    }
}
