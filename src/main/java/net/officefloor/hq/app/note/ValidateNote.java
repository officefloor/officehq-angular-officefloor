package net.officefloor.hq.app.note;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the note's text, trimmed; refuses a blank one. */
public class ValidateNote {
    public void validate(@RequestBody(required = false) NoteRequest request, Out<ValidNote> body)
            throws InvalidNoteException {
        String text = request == null || request.text() == null ? "" : request.text().trim();
        if (text.isEmpty()) throw new InvalidNoteException("A note cannot be blank.");
        if (text.length() > 2000) throw new InvalidNoteException("A note is at most 2000 characters.");
        body.set(new ValidNote(text));
    }
}
