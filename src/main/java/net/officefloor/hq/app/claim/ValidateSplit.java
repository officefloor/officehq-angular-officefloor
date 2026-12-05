package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the amount to split off from the body; a missing amount or one with more than two decimals is refused. */
public class ValidateSplit {
    public void validate(@RequestBody(required = false) SplitRequest request, Out<ValidSplit> body)
            throws InvalidClaimException {
        String amount = request == null || request.amount() == null ? "" : request.amount().trim();
        if (amount.isEmpty()) {
            throw new InvalidClaimException("Give the amount to split off.");
        }
        body.set(new ValidSplit(ClaimFieldsCheck.check(amount, null, null, "-").amountCents()));
    }
}
