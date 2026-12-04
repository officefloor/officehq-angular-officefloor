package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.variable.Val;

/**
 * Moves the claim to OPEN, refusing it when its status does not allow, gives it the sheet's next number and
 * records the signed-in user as the one who opened it; the claim as it now is goes on.
 */
public class OpenClaim {
    public Claim apply(@Val Claim claim, ClaimRepository repository, HttpServletRequest request)
            throws InvalidClaimStatusException {
        Claim opened = ClaimStatusChange.to(claim, ClaimStatus.OPEN, repository);
        String user = AuditLine.user(request);
        repository.setOpenedBy(opened.id(), user);
        return opened.withNumber(repository.assignNextNumber(opened.sheetId(), opened.id())).withOpenedBy(user);
    }
}
