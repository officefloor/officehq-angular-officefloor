package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the date a claim is settled as of from the body; refuses one that is not a real yyyy-MM-dd date (blank = now). */
public class ValidateSettleOn {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody(required = false) SettleRequest request, Out<SettleOn> body)
            throws InvalidClaimStatusException {
        String raw = request == null || request.on() == null ? "" : request.on().trim();
        LocalDate date = null;
        if (!raw.isEmpty()) {
            try {
                date = LocalDate.parse(raw, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidClaimStatusException("The settle date must be a date (yyyy-mm-dd).");
            }
        }
        body.set(new SettleOn(date));
    }
}
