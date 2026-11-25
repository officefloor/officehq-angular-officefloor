package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a split: its amount is a number with at most two decimals, more than 0.00. */
public class ValidateSplit {
    private static final Pattern AMOUNT = Pattern.compile("\\d{1,12}(\\.\\d{1,2})?");

    public void validate(@RequestBody SplitRequest request, Out<ValidSplit> split) throws InvalidClaimStatusException {
        String text = request == null || request.amount() == null ? "" : request.amount().trim();
        if (text.isEmpty()) {
            throw new InvalidClaimStatusException("Enter the amount to split off the claim", false);
        }
        if (!AMOUNT.matcher(text).matches()) {
            throw new InvalidClaimStatusException("The amount to split off must be a number with at most two decimals",
                    false);
        }
        BigDecimal amount = new BigDecimal(text).setScale(2);
        if (amount.signum() <= 0) {
            throw new InvalidClaimStatusException("The amount to split off must be more than 0.00", false);
        }
        split.set(new ValidSplit(amount));
    }
}
