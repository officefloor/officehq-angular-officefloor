package net.officefloor.hq.app.note;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The sheet's notes, newest first (as of a date: those added while the sheet's today was on or before it). */
public class ListNotes {
    public void list(@PathVariable("sheetId") String sheetId, NoteRepository repository,
            ObjectResponse<List<Note>> response) {
        response.send(repository.notes(sheetId == null ? "" : sheetId.trim()));
    }
}
