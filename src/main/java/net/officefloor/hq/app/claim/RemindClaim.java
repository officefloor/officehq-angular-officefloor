package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Reminds an OPEN or PENDING claim on the sheet's today; refused (nothing written) for a claim in any other
 * status or one already reminded on the sheet's today. The claim as it now is goes on.
 */
public class RemindClaim {
    public Claim apply(@Val Claim claim, ClaimRepository repository, SheetRepository sheets)
            throws InvalidClaimStatusException {
        if (!claim.status().isOpen()) {
            throw new InvalidClaimStatusException("Only an OPEN or PENDING claim can be reminded; this one is "
                    + claim.status() + ".");
        }
        LocalDate today = sheets.today(claim.sheetId());
        if (today.equals(claim.remindedOn())) {
            throw new InvalidClaimStatusException("This claim was already reminded today (" + today + ").");
        }
        repository.setRemindedOn(claim.id(), today);
        return claim.withRemindedOn(today);
    }
}
