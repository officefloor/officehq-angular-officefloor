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
 * PUT /api/sheets/{sheetId}/claims/{claimId}/hold: toggle an OPEN or PENDING claim's hold — hold it
 * when it is not held, release it when it is. A held claim, unless a statement binds it, counts in no
 * live total (as a claim dated within its person's hold). A claim in any other status, a viewer, a
 * claim in a closed period or an archived sheet is refused and writes nothing. Writes CLAIM_HELD or
 * CLAIM_RELEASED (the claim's fields) and the figures that moved.
 */
public class HoldClaim {
    public void hold(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimLockRequest request, ClaimStore store, SettingsStore settings, PeriodStore periods,
            Audit audit, Rollup rollup, ObjectResponse<Claim> response) throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidClaimException("Sign in first.");
        if (settings.viewer(sheet, user)) throw new InvalidClaimException(Role.VIEWER_REFUSED);
        if (settings.archived(sheet)) throw new InvalidClaimException(Role.ARCHIVED_REFUSED);
        long id = UnlockClaim.id(claimId);
        Claim claim = store.find(sheet, id);
        if (claim == null) throw new InvalidClaimException("No such claim on this sheet.");
        if (!"OPEN".equals(claim.status()) && !"PENDING".equals(claim.status()))
            throw new InvalidClaimException("Only an open or pending claim can be held or released.");
        ClaimGuard.notClosed(periods, sheet, claim);
        boolean held = !claim.held();
        Rollup.Snapshot before = rollup.snapshot(sheet);
        if (!store.hold(sheet, id, held))
            throw new InvalidClaimException("The claim was changed by someone else; reload the sheet.");
        audit.change(held ? "CLAIM_HELD" : "CLAIM_RELEASED", sheet, user,
                claim.auditFields(store.personName(sheet, claim.personId())));
        rollup.audit(sheet, user, before);
        response.send(store.find(sheet, id));
    }
}
