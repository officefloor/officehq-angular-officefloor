package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * A steward delegates the steward role to a user from a from-date (blank = the sheet's today) to a to-date,
 * inclusive, by the sheet's today. Anyone but a steward (one set as a steward, not one acting by a delegation), a
 * blank or bad user name, a bad date or a to-date before the from-date is refused and nothing changes.
 */
public class AddDelegation {
    public void delegate(@PathVariable("sheetId") String sheetId, @RequestBody DelegationRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        store.ensure(id);
        Archives.refuse(id, store);
        String by = user == null ? null : user.trim();
        if (by == null || by.isEmpty() || !"steward".equals(store.assignedRole(id, by))) {
            throw new InvalidSheetException("Only a steward can delegate the steward role.");
        }
        String name = request == null || request.user() == null ? "" : request.user().trim();
        if (name.isEmpty()) {
            throw new InvalidSheetException("A user name is required.");
        }
        if (name.length() > 200 || name.contains(" ")) {
            throw new InvalidSheetException("The user name must be one word of at most 200 characters.");
        }
        String fromText = request.from() == null ? "" : request.from().trim();
        LocalDate from = fromText.isEmpty() ? store.today(id) : date(fromText, "from");
        String toText = request.to() == null ? "" : request.to().trim();
        if (toText.isEmpty()) {
            throw new InvalidSheetException("A to-date is required.");
        }
        LocalDate to = date(toText, "to");
        if (to.isBefore(from)) {
            throw new InvalidSheetException("The to-date must not be before the from-date.");
        }
        store.addDelegation(id, name, by, from, to);
        audit.record(AuditLines.line("DELEGATED", id, by, "user=" + name, "from=" + from, "to=" + to));
        sheet.set(SheetResponse.of(id, store));
    }

    private static LocalDate date(String text, String which) throws InvalidSheetException {
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("The " + which + "-date must be a date (yyyy-mm-dd).");
        }
    }
}
