package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.regex.Pattern;

/**
 * The rules every new or edited claim keeps: an amount of 0.00 or more with up to two decimals, a date
 * that is a real yyyy-MM-dd date (blank = the sheet's today) and a note of at most 2000 characters.
 */
public final class ClaimFieldsCheck {
    private static final Pattern AMOUNT = Pattern.compile("(\\d{1,13})(?:\\.(\\d{1,2}))?");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    private ClaimFieldsCheck() {
    }

    /** The claim's fields once checked; throws when one breaks a rule. */
    public static ValidClaim check(String rawAmount, String rawDate, String rawNote) throws InvalidClaimException {
        String amount = rawAmount == null ? "" : rawAmount.trim();
        String date = rawDate == null ? "" : rawDate.trim();
        String note = rawNote == null ? "" : rawNote.trim();
        var m = AMOUNT.matcher(amount);
        if (!m.matches()) {
            throw new InvalidClaimException("The amount must be a number of 0.00 or more, with up to two decimals.");
        }
        String fraction = m.group(2) == null ? "0" : (m.group(2) + "0").substring(0, 2);
        long cents = Long.parseLong(m.group(1)) * 100 + Long.parseLong(fraction);
        LocalDate parsed = null;
        if (!date.isEmpty()) {
            try {
                parsed = LocalDate.parse(date, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidClaimException("The date must be a date (yyyy-mm-dd).");
            }
        }
        if (note.length() > 2000) {
            throw new InvalidClaimException("The note is too long.");
        }
        return new ValidClaim(cents, parsed, note);
    }
}
