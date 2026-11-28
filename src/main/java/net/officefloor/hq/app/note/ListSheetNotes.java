package net.officefloor.hq.app.note;

import net.officefloor.hq.app.history.AsOf;
import net.officefloor.hq.app.history.ChangeHistory;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** The sheet's notes, newest first (those added up to the end of the as-of date, when given). */
public class ListSheetNotes {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "asof", required = false) String asof, ChangeHistory history,
            SheetNoteRepository notes, ObjectResponse<SheetNotesResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        response.send(AsOf.read(history, id, asof, () -> new SheetNotesResponse(notes.list(id)),
                jdbc -> new SheetNotesResponse(new SheetNoteRepository(jdbc).list(id))));
    }
}
