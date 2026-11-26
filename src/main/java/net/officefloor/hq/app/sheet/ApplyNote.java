package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Adds the validated note to the sheet (creating the sheet when never loaded), stamped with the sheet's today and the
 * user, writes NOTE_ADDED and publishes the sheet.
 */
public class ApplyNote {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidNote note,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        String by = user == null ? "" : user.trim();
        repository.addNote(id, by, note.text());
        audit.noteAdded(id, by, note.text());
        sheet.set(repository.find(id));
    }
}
