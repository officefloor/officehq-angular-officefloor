package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Val;

/**
 * Moves the claim to OPEN, refusing it when its status does not allow, and gives it the sheet's next
 * number; the claim as it now is goes on.
 */
public class OpenClaim {
    public Claim apply(@Val Claim claim, ClaimRepository repository) throws InvalidClaimStatusException {
        Claim opened = ClaimStatusChange.to(claim, ClaimStatus.OPEN, repository);
        return opened.withNumber(repository.assignNextNumber(opened.sheetId(), opened.id()));
    }
}
