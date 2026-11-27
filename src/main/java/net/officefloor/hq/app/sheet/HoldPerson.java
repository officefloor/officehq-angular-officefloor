package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Put a person on hold from a date (blank = the sheet's today) to an optional to-date. A bad date, a to-date
 * before the from-date or an unknown person is refused and nothing changes. A hold ends on its to-date: there
 * is no release.
 */
public class HoldPerson {
    public void hold(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody HoldRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long pid = Claims.id(personId, "No such person on this sheet.");
        LocalDate fromDate = date(request == null ? null : request.from(), "The hold's from-date");
        LocalDate toDate = date(request == null ? null : request.to(), "The hold's to-date");
        store.ensure(id);
        LocalDate from = fromDate == null ? store.today(id) : fromDate;
        if (toDate != null && toDate.isBefore(from)) {
            throw new InvalidSheetException("The hold's to-date must not be before its from-date.");
        }
        Rollup before = Rollup.of(id, store);
        if (!store.addHold(id, pid, from, toDate)) {
            throw new InvalidSheetException("No such person on this sheet.");
        }
        audit.record(AuditLines.line("PERSON_HELD", id, user, "name=" + store.personName(id, pid),
                "from=" + from));
        sheet.set(Rollup.record(before, id, user, store, audit));
    }

    private static LocalDate date(String value, String what) throws InvalidSheetException {
        String text = value == null ? "" : value.trim();
        try {
            return text.isEmpty() ? null : LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException(what + " must be a date (yyyy-mm-dd).");
        }
    }
}
