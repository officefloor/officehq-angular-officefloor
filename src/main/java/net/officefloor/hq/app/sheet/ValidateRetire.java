package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a retirement: the from-date, when given, is a real date yyyy-MM-dd (blank takes the sheet's today). */
public class ValidateRetire {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody RetireRequest request, Out<ValidRetire> retire) throws InvalidPersonException {
        String text = request == null || request.from() == null ? "" : request.from().trim();
        LocalDate from = null;
        if (!text.isEmpty()) {
            try {
                from = LocalDate.parse(text, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("Enter a retirement date as yyyy-mm-dd");
            }
        }
        retire.set(new ValidRetire(from));
    }
}
