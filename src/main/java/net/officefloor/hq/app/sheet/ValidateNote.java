package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a sheet note: its text, trimmed, must not be blank. */
public class ValidateNote {
    public void validate(@RequestBody NoteRequest request, Out<ValidNote> note) throws InvalidNoteException {
        String text = request == null || request.text() == null ? "" : request.text().trim();
        if (text.isEmpty()) {
            throw new InvalidNoteException("Enter the note's text");
        }
        note.set(new ValidNote(text));
    }
}
