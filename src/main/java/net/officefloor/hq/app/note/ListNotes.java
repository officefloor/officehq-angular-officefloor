package net.officefloor.hq.app.note;

import java.util.List;
import net.officefloor.hq.app.statement.SheetHistory;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** GET /api/sheets/{sheetId}/notes: the sheet's notes, newest first; as of a date, those added while the
 *  sheet's today was on or before it. */
public class ListNotes {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "asOf", required = false) String asOf, NoteStore store,
            ObjectResponse<List<Note>> response) {
        response.send(store.list(sheetId == null ? "" : sheetId.trim(), SheetHistory.asOfParam(asOf)));
    }
}
