package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Cancel a claim's editor: release the signed-in user's lock on the claim. A claim another user's
 *  editor locks is refused, changing nothing; a claim not locked is left as it is. */
public class UnlockClaim {

    public void unlock(@Val Claim claim, @Val Sheet sheet, ClaimRepository repository,
            HttpServletRequest http) throws InvalidClaimException {
        String user = Audit.user(http);
        if (claim.isLockedByOther(user)) {
            throw new InvalidClaimException("The claim is being edited by " + claim.getLockedBy() + ".");
        }
        if (claim.getLockedBy() != null) {
            claim.setLockedBy(null);
            repository.save(claim);
        }
    }
}
