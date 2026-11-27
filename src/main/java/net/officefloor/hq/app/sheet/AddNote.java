package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Add a note (trimmed) to the sheet, kept with its user and the sheet's today. Writes NOTE_ADDED text=. A blank
 * note, a viewer or an archived sheet is refused and nothing is written.
 */
public class AddNote {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody NoteRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        store.ensure(id);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String by = user == null ? "" : user.trim();
        String text = request == null || request.text() == null ? "" : request.text().strip();
        if (text.isEmpty()) {
            throw new InvalidSheetException("A note cannot be blank.");
        }
        if (text.length() > 2000) {
            throw new InvalidSheetException("A note can be at most 2000 characters.");
        }
        store.addNote(id, by, store.today(id), text);
        audit.record(AuditLines.line("NOTE_ADDED", id, by, "text=" + text));
        sheet.set(SheetResponse.of(id, store));
    }
}
