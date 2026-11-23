package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the amount to split off a claim and check it is a number above 0.00 before anything is loaded. */
public class ValidateSplit {

    private static final Pattern AMOUNT = Pattern.compile("\\d+(\\.\\d{1,2})?");

    public void validate(@RequestBody SplitRequest request, Out<SplitAmount> amountOut) throws InvalidClaimException {
        String text = request == null || request.amount() == null ? "" : request.amount().trim();
        if (text.isEmpty()) {
            throw new InvalidClaimException("Give the amount to split off the claim.");
        }
        if (!AMOUNT.matcher(text).matches()) {
            throw new InvalidClaimException("The amount must be a number with up to two decimals.");
        }
        BigDecimal value = new BigDecimal(text).setScale(2);
        if (value.signum() <= 0) {
            throw new InvalidClaimException("The amount split off must be more than 0.00.");
        }
        amountOut.set(new SplitAmount(value));
    }
}
