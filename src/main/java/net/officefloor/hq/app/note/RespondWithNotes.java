package net.officefloor.hq.app.note;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithNotes {
    public void respond(@Val NotesResponse notes, ObjectResponse<NotesResponse> response) {
        response.send(notes);
    }
}
