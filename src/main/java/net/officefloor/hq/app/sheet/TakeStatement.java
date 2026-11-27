package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Take a person's statement: record their due-total now and bind each of their counting claims to the
 * figure it has now (releasing the others). Taken as of a date (on or before the sheet's today), it works on the
 * sheet as it stood at the end of that date instead, that date standing in for the sheet's today, and STATEMENT
 * gains asof=&lt;date&gt;. An unknown person, a date after the sheet's today, or a person not yet on the sheet then is
 * refused and nothing changes.
 */
public class TakeStatement {
    public void take(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody(required = false) StatementRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet)
            throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long pid = Claims.id(personId, "No such person on this sheet.");
        String text = request == null || request.asOf() == null ? "" : request.asOf().trim();
        LocalDate asOf = null;
        if (!text.isEmpty()) {
            try {
                asOf = LocalDate.parse(text);
            } catch (DateTimeParseException e) {
                throw new InvalidSheetException("The statement date must be a date (yyyy-mm-dd).");
            }
        }
        store.ensure(id);
        if (asOf != null && asOf.isAfter(store.today(id))) {
            throw new InvalidSheetException("A statement cannot be taken as of a date after the sheet's today.");
        }
        Rollup before = Rollup.of(id, store);
        SheetStore.Statement s = store.takeStatement(id, pid, asOf);
        if (s == null) {
            throw new InvalidSheetException("No such person on this sheet.");
        }
        String line = AuditLines.line("STATEMENT", id, user, "name=" + s.name(),
                "due-total=" + (s.dueTotal() == null ? "n/a" : s.dueTotal()), "claims=" + s.claims());
        audit.record(asOf == null ? line : line + " asof=" + asOf);
        sheet.set(Rollup.record(before, id, user, store, audit));
    }
}
