package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.regex.Pattern;

/** The checks of a claim's values, shared by every form that takes them. */
public final class ClaimChecks {

    private static final Pattern AMOUNT = Pattern.compile("-?\\d+(\\.\\d{1,2})?");

    private static final Pattern CORRECTS = Pattern.compile("(\\d{1,18})|(.+-\\d{1,18})");

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    private ClaimChecks() {
    }

    /** The claim's checked values; refuses a missing or malformed amount or date. */
    public static ClaimInput check(ClaimRequest request) throws InvalidClaimException {
        String amount = request == null || request.amount() == null ? "" : request.amount().trim();
        if (amount.isEmpty()) {
            throw new InvalidClaimException("Give the claim an amount.");
        }
        if (!AMOUNT.matcher(amount).matches()) {
            throw new InvalidClaimException("The amount must be a number with up to two decimals.");
        }
        String dateText = request.date() == null ? "" : request.date().trim();
        LocalDate date = null;
        if (!dateText.isEmpty()) {
            try {
                date = LocalDate.parse(dateText, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidClaimException("The date must be a real date (yyyy-mm-dd).");
            }
        }
        String note = request.note() == null ? "" : request.note().trim();
        BigDecimal value = new BigDecimal(amount).setScale(2);
        String correctsText = request.corrects() == null ? "" : request.corrects().trim();
        String corrects = null;
        if (!correctsText.isEmpty()) {
            if (!CORRECTS.matcher(correctsText).matches()) {
                throw new InvalidClaimException("The claim corrected must be given by its number.");
            }
            corrects = correctsText.matches("\\d+") ? String.valueOf(Long.parseLong(correctsText)) : correctsText;
        }
        if (value.signum() < 0 && corrects == null) {
            throw new InvalidClaimException(
                    "A negative amount is a correction: give the number of the settled claim it corrects.");
        }
        if (value.signum() >= 0 && corrects != null) {
            throw new InvalidClaimException("Only a correction (a negative amount) corrects a claim.");
        }
        String refText = request.ref() == null ? "" : request.ref().trim();
        return new ClaimInput(value, date, note, corrects, refText.isEmpty() ? null : refText,
                ClaimTags.normalise(request.tags()));
    }
}
