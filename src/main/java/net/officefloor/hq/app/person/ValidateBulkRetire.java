package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.LinkedHashSet;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the selected people and the retirement date; refuse an empty selection or a date that is not
 *  a real date before anything is loaded. */
public class ValidateBulkRetire {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody BulkRetireRequest request, Out<BulkRetireRequest> selected)
            throws InvalidPersonException {
        Set<Long> ids = new LinkedHashSet<>();
        if (request != null && request.personIds() != null) {
            for (Long id : request.personIds()) {
                if (id != null) {
                    ids.add(id);
                }
            }
        }
        if (ids.isEmpty()) {
            throw new InvalidPersonException("Select the people to retire.");
        }
        String from = request.from() == null ? "" : request.from().trim();
        LocalDate fromDate = null;
        if (!from.isEmpty()) {
            try {
                fromDate = LocalDate.parse(from, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("The retirement date must be a real date (yyyy-mm-dd).");
            }
        }
        selected.set(new BulkRetireRequest(ids.stream().toList(), from, fromDate));
    }
}
