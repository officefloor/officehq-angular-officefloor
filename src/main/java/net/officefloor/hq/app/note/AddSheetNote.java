package net.officefloor.hq.app.note;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Add a note to the sheet (text trimmed), dated the sheet's today. A blank note is refused, as is any
 * note from a viewer or on an archived sheet.
 */
public class AddSheetNote {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody SheetNoteRequest request,
            SheetRepository sheets, SettingRepository settings, SheetNoteRepository notes, Audit audit,
            ObjectResponse<SheetNotesResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        LocalDate today = sheets.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        settings.refuseViewer(id, by);
        String text = request.text() == null ? "" : request.text().trim();
        if (text.isEmpty()) throw new InvalidSheetException("Enter a note.");
        if (text.length() > 2000) throw new InvalidSheetException("The note is too long.");
        notes.add(id, today, by, text);
        audit.record("NOTE_ADDED sheet=" + id + " by=" + by + " text=" + text);
        response.send(new SheetNotesResponse(notes.list(id)));
    }
}
