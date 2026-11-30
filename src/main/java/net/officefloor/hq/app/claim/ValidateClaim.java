package net.officefloor.hq.app.claim;

import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateClaim {
    /** 0.00 or more, up to two decimals, at most 13 digits before the point. */
    private static final Pattern AMOUNT = Pattern.compile("\\d{1,13}(\\.\\d{1,2})?");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);
    static final int NOTE_MAX = 2000;

    public void validate(@RequestBody @Valid ClaimRequest request, Out<ValidClaim> body)
            throws InvalidClaimException {
        String amount = request.amount() == null ? "" : request.amount().trim();
        if (amount.isEmpty()) {
            throw new InvalidClaimException("A claim needs an amount.");
        }
        if (!AMOUNT.matcher(amount).matches()) {
            throw new InvalidClaimException("The amount must be a number of 0.00 or more with up to two decimals.");
        }
        String dateText = request.date() == null ? "" : request.date().trim();
        LocalDate date = null;
        if (!dateText.isEmpty()) {
            try {
                date = LocalDate.parse(dateText, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidClaimException("The date must be a date (yyyy-mm-dd).");
            }
        }
        String note = request.note() == null ? "" : request.note().trim();
        if (note.length() > NOTE_MAX) {
            throw new InvalidClaimException("The note is too long.");
        }
        body.set(new ValidClaim(request.user().trim(), new BigDecimal(amount).setScale(2), date, note));
    }
}
