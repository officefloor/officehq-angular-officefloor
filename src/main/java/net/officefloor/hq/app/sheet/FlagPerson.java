package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * A steward flags a person with a reason and an until date (PERSON_FLAGGED). While the sheet's today is on or before
 * the until date the person's row shows the reason and only a steward may open their claims; after it the flag shows
 * nothing and has no effect. Anyone else, a blank reason, a bad date or an unknown person is refused and nothing
 * changes. A new flag replaces the person's earlier one.
 */
public class FlagPerson {
    public void flag(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody FlagRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long pid = Claims.id(personId, "No such person on this sheet.");
        String by = user == null ? null : user.trim();
        if (!"steward".equals(store.role(id, by))) {
            throw new InvalidSheetException("Only a steward can flag a person.");
        }
        String reason = request == null || request.reason() == null ? "" : request.reason().strip();
        if (reason.isEmpty()) {
            throw new InvalidSheetException("A flag needs a reason.");
        }
        if (reason.length() > 500) {
            throw new InvalidSheetException("A flag's reason may be at most 500 characters.");
        }
        String text = request.until() == null ? "" : request.until().trim();
        LocalDate until;
        try {
            until = LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("The flag's until date must be a date (yyyy-mm-dd).");
        }
        store.ensure(id);
        if (!store.setFlag(id, pid, reason, until)) {
            throw new InvalidSheetException("No such person on this sheet.");
        }
        audit.record(AuditLines.line("PERSON_FLAGGED", id, user, "name=" + store.personName(id, pid),
                "reason=" + reason, "until=" + until));
        sheet.set(SheetResponse.of(id, store));
    }
}
