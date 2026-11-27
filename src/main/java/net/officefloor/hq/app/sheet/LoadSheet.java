package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Load a sheet by id, starting it empty when it was never loaded before. With an as-of date (header X-As-Of,
 * yyyy-mm-dd) the sheet is shown as it stood at the end of that date, the date standing in for its today.
 */
public class LoadSheet {
    public void load(@PathVariable("sheetId") String sheetId,
            @RequestHeader(name = "X-As-Of", required = false) String asOf, SheetStore store,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        store.ensure(id);
        String text = asOf == null ? "" : asOf.trim();
        if (text.isEmpty()) {
            sheet.set(SheetResponse.of(id, store));
            return;
        }
        LocalDate date;
        try {
            date = LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("The as-of date must be a date (yyyy-mm-dd).");
        }
        sheet.set(SheetResponse.asOf(id, store, date));
    }
}
