package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a deferral: its until-date is a real date yyyy-MM-dd. */
public class ValidateDefer {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody DeferRequest request, Out<ValidDefer> defer) throws InvalidClaimStatusException {
        String text = request == null || request.until() == null ? "" : request.until().trim();
        if (text.isEmpty()) {
            throw new InvalidClaimStatusException("Enter the date to defer the claim until", false);
        }
        try {
            defer.set(new ValidDefer(LocalDate.parse(text, ISO)));
        } catch (DateTimeParseException e) {
            throw new InvalidClaimStatusException("Enter the date to defer the claim until as yyyy-mm-dd", false);
        }
    }
}
