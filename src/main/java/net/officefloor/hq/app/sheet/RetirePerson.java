package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Retire a person from a date (blank = the sheet's today). A bad date or an unknown person is refused and
 * nothing changes.
 */
public class RetirePerson {
    public void retire(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody RetireRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet)
            throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long pid = Claims.id(personId, "No such person on this sheet.");
        String text = request == null || request.date() == null ? "" : request.date().trim();
        LocalDate parsed;
        try {
            parsed = text.isEmpty() ? null : LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("The retirement date must be a date (yyyy-mm-dd).");
        }
        store.ensure(id);
        Rollup before = Rollup.of(id, store);
        LocalDate from = parsed == null ? store.today(id) : parsed;
        if (!store.retirePerson(id, pid, from)) {
            throw new InvalidSheetException("No such person on this sheet.");
        }
        audit.record(AuditLines.line("PERSON_RETIRED", id, user, "name=" + store.personName(id, pid),
                "from=" + from));
        sheet.set(Rollup.record(before, id, user, store, audit));
    }
}
