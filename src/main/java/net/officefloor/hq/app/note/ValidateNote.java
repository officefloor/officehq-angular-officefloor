package net.officefloor.hq.app.note;

import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks an add of a note before anything is written: a signed-in user, a loaded sheet, not a viewer nor
 * an archived sheet, and a text that is not blank. Publishes the checked note.
 */
public class ValidateNote {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody NoteRequest request,
            SettingRepository settings, NoteRepository repository, Out<ValidNote> note) throws InvalidNoteException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        // The text goes into one audit field, so it is kept to one line with single spaces.
        String text = request == null || request.text() == null ? "" : request.text().trim().replaceAll("\\s+", " ");
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidNoteException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidNoteException("Load the sheet first.");
        }
        ViewerGuard.refuse(settings, id, by, InvalidNoteException::new);
        if (text.isEmpty()) {
            throw new InvalidNoteException("Enter the note's text.");
        }
        if (text.length() > 1000) {
            throw new InvalidNoteException("Keep the note to 1000 characters.");
        }
        note.set(new ValidNote(by, id, text));
    }
}
