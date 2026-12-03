package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.regex.Pattern;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate a claim's fields before anything is written. */
public class ValidateClaim {
    private static final Pattern AMOUNT = Pattern.compile("\\d{1,12}(\\.\\d{1,2})?");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody ClaimRequest request, Out<ClaimFields> fields)
            throws InvalidSheetRequestException {
        String amount = request == null || request.amount() == null ? "" : request.amount().trim();
        if (amount.isEmpty()) {
            throw new InvalidSheetRequestException("Enter an amount.");
        }
        if (!AMOUNT.matcher(amount).matches()) {
            throw new InvalidSheetRequestException("Enter an amount of 0.00 or more with up to two decimals.");
        }
        String rawDate = request.date() == null ? "" : request.date().trim();
        LocalDate date = null;
        if (!rawDate.isEmpty()) {
            try {
                date = LocalDate.parse(rawDate, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidSheetRequestException("Enter a date as yyyy-mm-dd.");
            }
        }
        String note = request.note() == null ? "" : request.note();
        if (note.length() > 2000) {
            throw new InvalidSheetRequestException("Enter a note of at most 2000 characters.");
        }
        fields.set(new ClaimFields(new BigDecimal(amount).setScale(2), date, note));
    }
}
