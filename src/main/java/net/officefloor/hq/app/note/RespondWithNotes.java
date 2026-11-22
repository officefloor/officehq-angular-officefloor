package net.officefloor.hq.app.note;

import java.util.List;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** The sheet's notes, newest first, after the one just added. */
public class RespondWithNotes {
    public void respond(@Val NoteChange change, NoteRepository repository, ObjectResponse<List<Note>> response) {
        response.send(repository.notes(change.sheetId()));
    }
}
