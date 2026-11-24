package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

/** A validated claim body: amount in cents, date, trimmed note and user. */
public record ClaimInput(long cents, LocalDate date, String note, String user) {

    private static final Pattern AMOUNT = Pattern.compile("\\d{1,10}(\\.\\d{1,2})?");

    /** Validate the body; a blank date takes {@code today} (the sheet's today). */
    public static ClaimInput of(ClaimRequest request, LocalDate today) throws InvalidClaimException {
        String amount = request == null || request.amount() == null ? "" : request.amount().trim();
        String date = request == null || request.date() == null ? "" : request.date().trim();
        String note = request == null || request.note() == null ? "" : request.note().trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidClaimException("Sign in first.");
        if (amount.isEmpty()) throw new InvalidClaimException("Enter an amount.");
        if (!AMOUNT.matcher(amount).matches())
            throw new InvalidClaimException("Enter an amount of 0.00 or more, with up to two decimals.");
        String[] parts = amount.split("\\.");
        long cents = Long.parseLong(parts[0]) * 100;
        if (parts.length > 1) cents += Long.parseLong(parts[1].length() == 1 ? parts[1] + "0" : parts[1]);
        LocalDate d;
        if (date.isEmpty()) {
            d = today;
        } else {
            try {
                d = LocalDate.parse(date);
            } catch (DateTimeParseException e) {
                throw new InvalidClaimException("Enter a date as yyyy-mm-dd.");
            }
        }
        if (note.length() > 1000) throw new InvalidClaimException("The note is too long.");
        return new ClaimInput(cents, d, note, user);
    }
}
