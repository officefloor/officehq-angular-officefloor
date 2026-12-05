package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the selected claim ids (none when it names none) and the new date (blank: the sheet's today); a malformed date is refused. */
public class ValidateBulkRedate {
    public void validate(@RequestBody(required = false) BulkRedateRequest request, Out<ValidBulkRedate> body,
            @PathVariable("sheetId") String sheetId, SheetRepository sheets)
            throws InvalidClaimException {
        String date = request == null || request.date() == null ? "" : request.date().trim();
        LocalDate parsed;
        try {
            parsed = date.isEmpty() ? sheets.today(sheetId.trim()) : LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            throw new InvalidClaimException("The new date must be a date (yyyy-mm-dd).");
        }
        List<String> ids = request == null || request.ids() == null ? List.of() : request.ids();
        body.set(new ValidBulkRedate(ids, parsed));
    }
}
