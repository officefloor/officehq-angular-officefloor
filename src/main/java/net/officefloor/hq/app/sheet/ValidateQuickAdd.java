package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Validates a quick-add by the rules of the person and claim forms: a name is required (trimmed, at most 200
 * characters) and the amount is required, a number 0.00 or more with at most two decimals.
 */
public class ValidateQuickAdd {
    private static final Pattern AMOUNT = Pattern.compile("\\d{1,12}(\\.\\d{1,2})?");

    public void validate(@RequestBody QuickAddRequest request, Out<ValidQuickAdd> quickAdd)
            throws InvalidPersonException, InvalidClaimException {
        String name = request == null || request.name() == null ? "" : request.name().trim();
        String amount = request == null || request.amount() == null ? "" : request.amount().trim();
        if (name.isEmpty()) {
            throw new InvalidPersonException("Enter a name");
        }
        if (name.length() > 200) {
            throw new InvalidPersonException("A name must be at most 200 characters");
        }
        if (amount.isEmpty()) {
            throw new InvalidClaimException("Enter an amount");
        }
        if (!AMOUNT.matcher(amount).matches()) {
            throw new InvalidClaimException("An amount must be 0.00 or more with at most two decimals");
        }
        quickAdd.set(new ValidQuickAdd(name, new BigDecimal(amount).setScale(2)));
    }
}
