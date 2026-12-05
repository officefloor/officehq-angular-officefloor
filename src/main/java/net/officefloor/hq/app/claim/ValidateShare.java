package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the share from the body: a person must be chosen and the share must have up to two decimals and be more than 0.00 and at most 100.00. */
public class ValidateShare {
    public void validate(@RequestBody(required = false) ShareRequest request, Out<ValidShare> body)
            throws InvalidClaimException {
        String person = request == null || request.personId() == null ? "" : request.personId().trim();
        String share = request == null || request.share() == null ? "" : request.share().trim();
        long personId;
        try {
            personId = Long.parseLong(person);
        } catch (NumberFormatException e) {
            throw new InvalidClaimException("Choose a person to share the claim with.");
        }
        if (!share.matches("\\d{1,3}(\\.\\d{1,2})?")) {
            throw new InvalidClaimException("A share must be a number with up to two decimals.");
        }
        long bp = new java.math.BigDecimal(share).movePointRight(2).longValueExact();
        if (bp <= 0 || bp > 10000) {
            throw new InvalidClaimException("A share must be more than 0.00 and at most 100.00.");
        }
        body.set(new ValidShare(personId, bp));
    }
}
