package net.officefloor.hq.app.note;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Responds 201 with the added note. */
public class RespondWithNoteCreated {
    public void respond(@Val NoteResponse note, ObjectResponse<ResponseEntity<NoteResponse>> response) {
        response.send(new ResponseEntity<>(note, HttpStatus.CREATED));
    }
}
