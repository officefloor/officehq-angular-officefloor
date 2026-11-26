package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a plan's new amount by the claim form's rules (no correction). */
public class ValidatePlanAmount {
    public void validate(@RequestBody PlanAmountRequest request, Out<ValidPlanAmount> amount)
            throws InvalidClaimException {
        if (request == null) {
            throw new InvalidClaimException("Enter an amount");
        }
        amount.set(new ValidPlanAmount(ClaimRules.check(request.amount(), null, null, null).amount()));
    }
}
