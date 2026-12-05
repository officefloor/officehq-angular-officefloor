package net.officefloor.hq.app.note;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Responds 201 with the note just added. */
public class RespondWithNoteAdded {
    public void respond(@Parameter Note n, ObjectResponse<ResponseEntity<NoteResponse>> response) {
        response.send(new ResponseEntity<>(NoteResponse.from(n), HttpStatus.CREATED));
    }
}
