package net.officefloor.hq.app.claim;

import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateClaim {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);
    static final int NOTE_MAX = 2000;

    public void validate(@RequestBody @Valid ClaimRequest request, Out<ValidClaim> body)
            throws InvalidClaimException {
        BigDecimal amount = ClaimAmount.parseSigned(request.amount());
        Integer corrects = ClaimAmount.corrects(request.corrects(), amount);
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
        body.set(new ValidClaim(request.user().trim(), amount, date, note, corrects));
    }
}
