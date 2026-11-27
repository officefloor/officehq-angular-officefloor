package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Load a sheet by id, starting it empty when it was never loaded before. With an as-of date (header X-As-Of,
 * yyyy-mm-dd) the sheet is shown as it stood at the end of that date, the date standing in for its today. With a
 * preview date (header X-Preview, yyyy-mm-dd) the sheet's records as they stand are shown with every figure worked
 * out as if its today were that date; nothing is changed.
 */
public class LoadSheet {
    public void load(@PathVariable("sheetId") String sheetId,
            @RequestHeader(name = "X-As-Of", required = false) String asOf,
            @RequestHeader(name = "X-Preview", required = false) String preview, SheetStore store,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        store.ensure(id);
        String text = asOf == null ? "" : asOf.trim();
        if (!text.isEmpty()) {
            sheet.set(SheetResponse.asOf(id, store, date(text, "The as-of date must be a date (yyyy-mm-dd).")));
            return;
        }
        String previewText = preview == null ? "" : preview.trim();
        if (!previewText.isEmpty()) {
            sheet.set(SheetResponse.preview(id, store,
                    date(previewText, "The preview date must be a date (yyyy-mm-dd).")));
            return;
        }
        sheet.set(SheetResponse.of(id, store));
    }

    private static LocalDate date(String text, String error) throws InvalidSheetException {
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException(error);
        }
    }
}
