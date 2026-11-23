package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Change a claim's amount, date and note; a blank date takes the sheet's today. */
public class ApplyClaim {

    public void apply(@Val ClaimInput input, @Val Sheet sheet, @Val Claim claim, ClaimRepository repository) {
        claim.setAmount(input.amount());
        claim.setDate(input.dateOn(sheet));
        claim.setNote(input.note());
        repository.save(claim);
    }
}
