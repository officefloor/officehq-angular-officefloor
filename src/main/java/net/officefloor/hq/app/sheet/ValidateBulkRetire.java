package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a bulk retire: at least one person selected and the from-date, when given, a real date yyyy-MM-dd. */
public class ValidateBulkRetire {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody BulkRetireRequest request, Out<BulkRetireRequest> body)
            throws InvalidPersonException {
        List<Long> ids = new ArrayList<>();
        if (request != null && request.personIds() != null) {
            request.personIds().stream().filter(p -> p != null).forEach(ids::add);
        }
        if (ids.isEmpty()) {
            throw new InvalidPersonException("Select at least one person");
        }
        String from = request.from() == null ? "" : request.from().trim();
        if (!from.isEmpty()) {
            try {
                from = LocalDate.parse(from, ISO).toString();
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("Enter a retirement date as yyyy-mm-dd");
            }
        }
        body.set(new BulkRetireRequest(ids, from));
    }
}
