package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the retirement and check its date is a real date (or blank) before anything is loaded. */
public class ValidateRetire {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody RetireRequest request, Out<RetireInput> inputOut) throws InvalidPersonException {
        String text = request == null || request.from() == null ? "" : request.from().trim();
        LocalDate from = null;
        if (!text.isEmpty()) {
            try {
                from = LocalDate.parse(text, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("The retirement date must be a real date (yyyy-mm-dd).");
            }
        }
        inputOut.set(new RetireInput(from));
    }
}
