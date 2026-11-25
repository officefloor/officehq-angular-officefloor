package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Validates a claim: the amount is required, a number with at most two decimals — a negative one is a correction,
 * which must name (corrects) the number of the claim it corrects, and only a correction may name one; the
 * date, when given, is a real date yyyy-MM-dd (blank takes the sheet's today); the note may be empty.
 */
public class ValidateClaim {
    private static final Pattern AMOUNT = Pattern.compile("-?\\d{1,12}(\\.\\d{1,2})?");
    private static final Pattern NUMBER = Pattern.compile("[1-9]\\d{0,8}|\\S.{0,199}-[1-9]\\d{0,8}");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody ClaimRequest request, Out<ValidClaim> claim) throws InvalidClaimException {
        String amount = request == null || request.amount() == null ? "" : request.amount().trim();
        String date = request == null || request.date() == null ? "" : request.date().trim();
        String note = request == null || request.note() == null ? "" : request.note().trim();
        if (amount.isEmpty()) {
            throw new InvalidClaimException("Enter an amount");
        }
        if (!AMOUNT.matcher(amount).matches()) {
            throw new InvalidClaimException("An amount must be a number with at most two decimals");
        }
        LocalDate day = null;
        if (!date.isEmpty()) {
            try {
                day = LocalDate.parse(date, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidClaimException("Enter a date as yyyy-mm-dd");
            }
        }
        if (note.length() > 1000) {
            throw new InvalidClaimException("A note must be at most 1000 characters");
        }
        String corrects = request == null || request.corrects() == null ? "" : request.corrects().trim();
        BigDecimal value = new BigDecimal(amount).setScale(2);
        String number = null;
        if (!corrects.isEmpty()) {
            if (!NUMBER.matcher(corrects).matches()) {
                throw new InvalidClaimException("Enter the number of the claim corrected: a whole number, or a period number such as P1-2");
            }
            number = corrects;
        }
        if (value.signum() < 0 && number == null) {
            throw new InvalidClaimException("A negative amount is a correction: name the number of the SETTLED claim it corrects");
        }
        if (value.signum() >= 0 && number != null) {
            throw new InvalidClaimException("Only a negative amount (a correction) can name a claim it corrects");
        }
        claim.set(new ValidClaim(value, day, note, number));
    }
}
