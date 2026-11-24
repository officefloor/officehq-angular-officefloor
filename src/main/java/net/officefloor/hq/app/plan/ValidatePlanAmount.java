package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind a plan's new amount and check it as the plan form does (up to two decimals, not negative),
 *  before anything is loaded or written. */
public class ValidatePlanAmount {

    private static final Pattern AMOUNT = Pattern.compile("\\d+(\\.\\d{1,2})?");

    public void validate(@RequestBody PlanAmountRequest request, Out<BigDecimal> amountOut) throws InvalidPlanException {
        String amount = request == null || request.amount() == null ? "" : request.amount().trim();
        if (amount.isEmpty()) {
            throw new InvalidPlanException("Give the plan an amount.");
        }
        if (!AMOUNT.matcher(amount).matches()) {
            throw new InvalidPlanException("The amount must be a number, not negative, with up to two decimals.");
        }
        amountOut.set(new BigDecimal(amount).setScale(2));
    }
}
