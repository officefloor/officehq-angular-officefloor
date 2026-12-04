package net.officefloor.hq.app.note;

import java.util.List;
import net.officefloor.hq.app.asof.AsOfHistory;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** GET /api/sheets/{sheetId}/notes: the sheet's notes newest first (as of a date: those added by its end). */
public class ListNotes {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestHeader(name = AsOfHistory.HEADER, required = false) String asOf,
            @RequestHeader(name = AsOfHistory.PREVIEW_HEADER, required = false) String preview, AsOfHistory history,
            NoteStore store, ObjectResponse<List<Note>> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        response.send(history.read(sheet, asOf, preview, () -> store.list(sheet)));
    }
}
