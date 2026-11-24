package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/claims/{claimId}/lock: open a claim's editor, locking the claim for every
 * other user until it is saved or cancelled, or the sheet's today changes. A viewer, an archived
 * sheet, a claim that is not a draft, one dated in a closed period, or one another user holds is
 * refused and takes no lock. Writes no audit record.
 */
public class LockClaim {
    public void lock(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimLockRequest request, ClaimStore store, PeriodStore periods, SettingsStore roles,
            ObjectResponse<Claim> response) throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidClaimException("Sign in first.");
        if (roles.viewer(sheet, user)) throw new InvalidClaimException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidClaimException(Role.ARCHIVED_REFUSED);
        long id = UnlockClaim.id(claimId);
        Claim claim = store.find(sheet, id);
        if (claim == null) throw new InvalidClaimException("No such claim on this sheet.");
        if (!"DRAFT".equals(claim.status()))
            throw new InvalidClaimException("Only a draft claim can be edited; void it and add a new one.");
        ClaimGuard.notClosed(periods, sheet, LocalDate.parse(claim.date()));
        ClaimGuard.notLockedByOther(claim, user);
        if (!store.lock(sheet, id, user))
            throw new InvalidClaimException("The claim was changed by someone else; reload the sheet.");
        response.send(store.find(sheet, id));
    }
}
