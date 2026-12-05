package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the bulk retire from the body; refuses a from-date that is not a real yyyy-mm-dd date. No ids: none selected. */
public class ValidateBulkRetire {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody(required = false) BulkRetireRequest request, Out<BulkRetireRequest> body)
            throws InvalidPersonException {
        String from = request == null || request.from() == null ? "" : request.from().trim();
        if (!from.isEmpty()) {
            try {
                from = LocalDate.parse(from, ISO).toString();
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("The retirement date must be a date (yyyy-mm-dd).");
            }
        }
        List<String> ids = request == null || request.ids() == null ? List.of() : request.ids();
        body.set(new BulkRetireRequest(ids, from));
    }
}
