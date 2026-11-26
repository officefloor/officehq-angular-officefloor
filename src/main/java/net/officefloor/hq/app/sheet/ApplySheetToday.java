package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/** Change a sheet's today. A date that is not a real yyyy-MM-dd date is refused and nothing changes. */
public class ApplySheetToday {
    public void apply(@PathVariable("sheetId") String sheetId, @RequestBody TodayRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        String text = request == null || request.date() == null ? "" : request.date().trim();
        LocalDate today;
        try {
            today = LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("Today must be a date (yyyy-mm-dd).");
        }
        store.ensure(id);
        store.setToday(id, today);
        audit.record("sheet-today sheet=" + id + " by=" + (user == null ? "" : user.trim()) + " date=" + today);
        sheet.set(new SheetResponse(id, today.toString()));
    }
}
