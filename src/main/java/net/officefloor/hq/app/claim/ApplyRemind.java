package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Remind an OPEN or PENDING claim: it shows the sheet's today as its reminded date. A claim in any
 *  other status, or one already reminded on the sheet's today, is refused, changing nothing. */
public class ApplyRemind {

    public void apply(@Val Claim claim, @Val Sheet sheet, ClaimRepository repository) throws InvalidClaimException {
        if (!claim.getStatus().isOpen()) {
            throw new InvalidClaimException("Only an OPEN or PENDING claim can be reminded; this one is "
                    + claim.getStatus() + ".");
        }
        if (sheet.getToday() == null) {
            throw new InvalidClaimException("The sheet has no today to remind on.");
        }
        if (sheet.getToday().equals(claim.getRemindedOn())) {
            throw new InvalidClaimException("This claim was already reminded on " + sheet.getToday() + ".");
        }
        claim.setRemindedOn(sheet.getToday());
        repository.save(claim);
    }
}
