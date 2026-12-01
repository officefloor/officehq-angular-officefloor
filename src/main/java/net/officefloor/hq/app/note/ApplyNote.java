package net.officefloor.hq.app.note;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class ApplyNote {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidNote request, SheetRepository sheets,
            NoteRepository notes, Audit audit, Out<NotesResponse> out) throws SheetNotFoundException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        notes.add(id, today, request.user(), request.text());
        audit.change("NOTE_ADDED", id, request.user(), "text=" + request.text());
        out.set(new NotesResponse(notes.list(id, null)));
    }
}
