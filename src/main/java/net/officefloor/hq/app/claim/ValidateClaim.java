package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Reads the claim from the body; refuses an amount that is missing or has more than two decimals,
 * a negative amount (a correction) that names no claim it corrects, and a date that is not a real yyyy-MM-dd date (a blank date takes the sheet's today).
 */
public class ValidateClaim {
    public void validate(@RequestBody ClaimRequest request, Out<ValidClaim> body) throws InvalidClaimException {
        body.set(request == null ? ClaimFieldsCheck.check(null, null, null, null, null, null)
                : ClaimFieldsCheck.check(request.amount(), request.date(), request.note(), request.corrects(), request.ref(), request.tags()));
    }
}
