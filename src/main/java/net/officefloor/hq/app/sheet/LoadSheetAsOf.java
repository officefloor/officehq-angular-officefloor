package net.officefloor.hq.app.sheet;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Reads the sheet named by the path as it stood at the end of the date given, that date standing in for its today.
 *  Nothing is written. */
public class LoadSheetAsOf {
    public void load(@PathVariable("sheetId") String sheetId, @RequestParam("date") String date,
            SheetHistory history, Out<Sheet> sheet) throws InvalidSheetIdException, InvalidTodayException, SQLException {
        String id = SheetIds.valid(sheetId);
        LocalDate asOf;
        try {
            asOf = LocalDate.parse(date == null ? "" : date.trim());
        } catch (DateTimeParseException e) {
            throw new InvalidTodayException("The as-of date must be a date (yyyy-MM-dd).");
        }
        sheet.set(history.findAsOf(id, asOf));
    }
}
