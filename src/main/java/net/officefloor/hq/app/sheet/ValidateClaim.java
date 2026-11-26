package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Validates a claim: the amount is required, a number with at most two decimals — a negative one is a correction,
 * which must name (corrects) the number of the claim it corrects, and only a correction may name one; the
 * date, when given, is a real date yyyy-MM-dd (blank takes the sheet's today); the note may be empty.
 */
public class ValidateClaim {
    public void validate(@RequestBody ClaimRequest request, Out<ValidClaim> claim) throws InvalidClaimException {
        claim.set(ClaimRules.check(request == null ? null : request.amount(), request == null ? null : request.date(),
                request == null ? null : request.note(), request == null ? null : request.corrects(),
                request == null ? null : request.ref(), request == null ? null : request.tags()));
    }
}
