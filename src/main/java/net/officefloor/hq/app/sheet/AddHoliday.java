package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Add a holiday to the sheet's list. A blank or bad date, or a date already on the list, is refused and nothing
 * changes. Writes HOLIDAY_ADDED date=. A claim's due-by fixed afterwards skips it as a non-business day, and
 * every claim not SETTLED or VOID whose due-by is on or after it is re-fixed from its date with the terms it was
 * fixed with, over the holidays now on the sheet; ROLLUP/TOTALS lines follow when any figure moved.
 */
public class AddHoliday {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody HolidayRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        store.ensure(id);
        Archives.refuse(id, store);
        String by = user == null ? "" : user.trim();
        if ("viewer".equals(store.role(id, by))) {
            throw new InvalidSheetException("A viewer cannot add a holiday.");
        }
        String text = request == null || request.date() == null ? "" : request.date().trim();
        if (text.isEmpty()) {
            throw new InvalidSheetException("A date is required.");
        }
        LocalDate date;
        try {
            date = LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("The date must be a date (yyyy-mm-dd).");
        }
        Rollup before = Rollup.of(id, store);
        if (!store.addHoliday(id, date)) {
            throw new InvalidSheetException(date + " is already a holiday.");
        }
        audit.record(AuditLines.line("HOLIDAY_ADDED", id, by, "date=" + date));
        sheet.set(Rollup.record(before, id, by, store, audit));
    }
}
