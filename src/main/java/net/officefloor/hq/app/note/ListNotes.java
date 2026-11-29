package net.officefloor.hq.app.note;

import java.util.List;
import net.officefloor.hq.app.AsOfDate;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Responds with the notes on the sheet, newest first (those added by the as-of date, when given). */
public class ListNotes {
    public void list(@PathVariable("sheetId") String sheetId, @RequestParam(value = "asOf", required = false) String asOf,
            NoteRepository repository, ObjectResponse<List<NoteResponse>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        response.send(repository.list(id, AsOfDate.parse(asOf)));
    }
}
