package net.officefloor.hq.app.note;

import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate a note before anything is written: trimmed, not blank. */
public class ValidateNote {
    public void validate(@RequestBody NoteRequest request, Out<String> text) throws InvalidSheetRequestException {
        String t = request == null || request.text() == null ? "" : request.text().trim();
        if (t.isEmpty()) {
            throw new InvalidSheetRequestException("Enter the note's text.");
        }
        if (t.length() > 2000) {
            throw new InvalidSheetRequestException("A note is at most 2000 characters.");
        }
        text.set(t);
    }
}
