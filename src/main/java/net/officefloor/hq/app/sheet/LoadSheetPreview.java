package net.officefloor.hq.app.sheet;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Reads the sheet named by the path over its current records, the date given standing in for its today (the
 *  preview). Nothing is written. */
public class LoadSheetPreview {
    public void load(@PathVariable("sheetId") String sheetId, @RequestParam("date") String date,
            SheetHistory history, Out<Sheet> sheet) throws InvalidSheetIdException, InvalidTodayException, SQLException {
        String id = SheetIds.valid(sheetId);
        LocalDate preview;
        try {
            preview = LocalDate.parse(date == null ? "" : date.trim());
        } catch (DateTimeParseException e) {
            throw new InvalidTodayException("The preview date must be a date (yyyy-MM-dd).");
        }
        sheet.set(history.findPreview(id, preview));
    }
}
