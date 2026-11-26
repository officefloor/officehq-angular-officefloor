package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a claim share: a person chosen and a share percent with at most two decimals, more than 0.00 and at most
 *  100.00. */
public class ValidateShare {

    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    public void validate(@RequestBody ShareRequest request, Out<ValidShare> share) throws InvalidClaimException {
        if (request == null || request.personId() == null) {
            throw new InvalidClaimException("Choose a person to share with");
        }
        String text = request.share() == null ? "" : request.share().trim();
        if (!text.matches("\\d{1,3}(\\.\\d{1,2})?")) {
            throw new InvalidClaimException("A share is a percent with at most two decimals");
        }
        BigDecimal value = new BigDecimal(text).setScale(2);
        if (value.signum() <= 0 || value.compareTo(HUNDRED) > 0) {
            throw new InvalidClaimException("A share is more than 0.00 and at most 100.00");
        }
        share.set(new ValidShare(request.personId(), value));
    }
}
