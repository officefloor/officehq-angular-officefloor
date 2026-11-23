package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Change a claim's amount, date and note; a blank date takes the sheet's today. A claim dated, or to be
 *  dated, inside a closed period is refused. */
public class ApplyClaim {

    public void apply(@Val ClaimInput input, @Val Sheet sheet, @Val Claim claim, ClaimRepository repository,
            PeriodRepository periods) throws InvalidClaimException {
        ClosedPeriods.refuseIfClosed(periods, sheet.getId(), "edited", claim.getDate(), input.dateOn(sheet));
        claim.setAmount(input.amount());
        claim.setDate(input.dateOn(sheet));
        claim.setNote(input.note());
        repository.save(claim);
    }
}
