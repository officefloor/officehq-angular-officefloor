package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.util.regex.Pattern;

/** The rule for a claim's amount, shared by every way a claim is added or edited. */
public final class ClaimAmount {
    /** 0.00 or more, up to two decimals, at most 13 digits before the point. */
    private static final Pattern AMOUNT = Pattern.compile("\\d{1,13}(\\.\\d{1,2})?");
    /** As {@link #AMOUNT}, or below zero with a leading minus (a correction's). */
    private static final Pattern SIGNED = Pattern.compile("-?\\d{1,13}(\\.\\d{1,2})?");
    /** A claim number: a whole number from 1, or a period number "<period name>-<n>" / "X-<n>". */
    private static final Pattern NUMBER = Pattern.compile("(?:.{1,200}-)?0*[1-9]\\d{0,8}");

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

    /**
     * The amount of a claim that may be a correction, as typed, checked and to two decimals: below
     * zero is allowed here (the claim must then name the claim it corrects).
     */
    public static BigDecimal parseSigned(String typed) throws InvalidClaimException {
        String amount = typed == null ? "" : typed.trim();
        if (amount.isEmpty()) {
            throw new InvalidClaimException("A claim needs an amount.");
        }
        if (!SIGNED.matcher(amount).matches()) {
            throw new InvalidClaimException("The amount must be a number with up to two decimals.");
        }
        return new BigDecimal(amount).setScale(2);
    }

    /**
     * The number of the claim a correction corrects, as typed: null when blank. Refused when it is not a
     * claim number, when a negative amount names none, or when an amount of 0.00 or more names one.
     */
    public static String corrects(String typed, BigDecimal amount) throws InvalidClaimException {
        String text = typed == null ? "" : typed.trim();
        String number = null;
        if (!text.isEmpty()) {
            if (!NUMBER.matcher(text).matches()) {
                throw new InvalidClaimException("The claim corrected must be given by its number.");
            }
            number = text.matches("\\d+") ? String.valueOf(Integer.parseInt(text)) : text;
        }
        if (amount.signum() < 0 && number == null) {
            throw new InvalidClaimException(
                    "A negative amount is a correction: name the number of the settled claim it corrects.");
        }
        if (amount.signum() >= 0 && number != null) {
            throw new InvalidClaimException("Only a negative amount (a correction) can correct a claim.");
        }
        return number;
    }
}
