package net.officefloor.hq.app.note;

import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/notes: add a note (trimmed) dated the sheet's today; a blank note, a
 *  viewer or an archived sheet is refused. Writes NOTE_ADDED; returns the sheet's notes, newest first. */
public class AddNote {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody NoteRequest request, SheetStore sheets,
            SettingsStore settings, NoteStore store, Audit audit, ObjectResponse<List<Note>> response)
            throws InvalidNoteException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String text = request == null || request.text() == null ? "" : request.text().trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidNoteException("Sign in first.");
        if (settings.viewer(sheet, user)) throw new InvalidNoteException(Role.VIEWER_REFUSED);
        if (settings.archived(sheet)) throw new InvalidNoteException(Role.ARCHIVED_REFUSED);
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidNoteException("Load the sheet first.");
        if (text.isEmpty()) throw new InvalidNoteException("Enter a note.");
        if (text.length() > 2000) throw new InvalidNoteException("A note is at most 2000 characters.");
        store.add(sheet, text, user, today);
        audit.change("NOTE_ADDED", sheet, user, "text=" + text);
        response.send(store.list(sheet, null));
    }
}
