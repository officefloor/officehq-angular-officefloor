package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Defers an OPEN claim until a date after the sheet's today; refused (nothing written) for a claim that is not
 * OPEN or a date not after today. The claim as it now is goes on.
 */
public class DeferClaim {
    public Claim apply(@Val ValidDefer request, @Val Claim claim, ClaimRepository repository, SheetRepository sheets)
            throws InvalidClaimStatusException, InvalidClaimException {
        if (claim.status() != ClaimStatus.OPEN) {
            throw new InvalidClaimStatusException("Only an OPEN claim can be deferred; this one is "
                    + claim.status() + ".");
        }
        LocalDate today = sheets.today(claim.sheetId());
        if (!request.until().isAfter(today)) {
            throw new InvalidClaimException("A claim can only be deferred to a date after the sheet's today ("
                    + today + ").");
        }
        repository.setDeferredUntil(claim.id(), request.until());
        return claim.withDeferredUntil(request.until());
    }
}
