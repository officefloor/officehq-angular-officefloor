package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a bulk hold: at least one person selected and the from- and to-dates, when given, real dates yyyy-MM-dd. */
public class ValidateBulkHold {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody BulkHoldRequest request, Out<BulkHoldRequest> body) throws InvalidPersonException {
        List<Long> ids = new ArrayList<>();
        if (request != null && request.personIds() != null) {
            request.personIds().stream().filter(p -> p != null).forEach(ids::add);
        }
        if (ids.isEmpty()) {
            throw new InvalidPersonException("Select at least one person");
        }
        String from = parse(request.from(), "Enter a hold's from-date as yyyy-mm-dd");
        String to = parse(request.to(), "Enter a hold's to-date as yyyy-mm-dd");
        body.set(new BulkHoldRequest(ids, from, to));
    }

    private static String parse(String value, String message) throws InvalidPersonException {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty()) {
            return "";
        }
        try {
            return LocalDate.parse(text, ISO).toString();
        } catch (DateTimeParseException e) {
            throw new InvalidPersonException(message);
        }
    }
}
