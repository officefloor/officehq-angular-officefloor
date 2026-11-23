package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.LinkedHashSet;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the selected claim ids and their new date; refuse an empty selection or a date that is not
 *  real before anything is loaded. A blank date stands for the sheet's today. */
public class ValidateBulkRedate {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody BulkRedateRequest request, Out<BulkRedateSelection> selected)
            throws InvalidClaimException {
        Set<Long> ids = new LinkedHashSet<>();
        if (request != null && request.claimIds() != null) {
            for (Long id : request.claimIds()) {
                if (id != null) {
                    ids.add(id);
                }
            }
        }
        if (ids.isEmpty()) {
            throw new InvalidClaimException("Select the claims to re-date.");
        }
        String text = request.date() == null ? "" : request.date().trim();
        LocalDate date = null;
        if (!text.isEmpty()) {
            try {
                date = LocalDate.parse(text, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidClaimException("The date must be a real date (yyyy-mm-dd).");
            }
        }
        selected.set(new BulkRedateSelection(ids.stream().toList(), date));
    }
}
