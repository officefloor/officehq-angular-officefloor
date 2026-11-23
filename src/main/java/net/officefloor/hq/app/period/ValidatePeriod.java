package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the period and check it on its own before anything is loaded or written. */
public class ValidatePeriod {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody PeriodRequest request, Out<PeriodInput> body) throws InvalidPeriodException {
        String name = request == null || request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidPeriodException("Type a name for the period.");
        }
        if (name.length() > 200 || name.chars().anyMatch(Character::isWhitespace)) {
            throw new InvalidPeriodException("The period's name must be one word of at most 200 characters.");
        }
        LocalDate from = date(request.from(), "from-date");
        LocalDate to = date(request.to(), "to-date");
        if (from.isAfter(to)) {
            throw new InvalidPeriodException("The from-date must be on or before the to-date.");
        }
        String capText = request.cap() == null ? "" : request.cap().trim();
        Integer cap = null;
        if (!capText.isEmpty()) {
            if (!capText.matches("[0-9]{1,6}") || Integer.parseInt(capText) < 1) {
                throw new InvalidPeriodException("The cap must be a whole number of at least 1, or blank for none.");
            }
            cap = Integer.parseInt(capText);
        }
        body.set(new PeriodInput(name, from, to, cap));
    }

    private static LocalDate date(String text, String what) throws InvalidPeriodException {
        try {
            return LocalDate.parse(text == null ? "" : text.trim(), ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidPeriodException("The " + what + " must be a real date (yyyy-mm-dd).");
        }
    }
}
