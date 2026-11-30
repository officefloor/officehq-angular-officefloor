package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.util.regex.Pattern;

/** The rule for a claim's amount, shared by every way a claim is added or edited. */
public final class ClaimAmount {
    /** 0.00 or more, up to two decimals, at most 13 digits before the point. */
    private static final Pattern AMOUNT = Pattern.compile("\\d{1,13}(\\.\\d{1,2})?");

    private ClaimAmount() {
    }

    /** The amount as typed, checked and to two decimals; refused when missing or malformed. */
    public static BigDecimal parse(String typed) throws InvalidClaimException {
        String amount = typed == null ? "" : typed.trim();
        if (amount.isEmpty()) {
            throw new InvalidClaimException("A claim needs an amount.");
        }
        if (!AMOUNT.matcher(amount).matches()) {
            throw new InvalidClaimException("The amount must be a number of 0.00 or more with up to two decimals.");
        }
        return new BigDecimal(amount).setScale(2);
    }
}
