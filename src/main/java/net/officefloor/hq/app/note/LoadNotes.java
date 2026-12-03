package net.officefloor.hq.app.note;

import net.officefloor.hq.app.asof.AsOfView;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

public class LoadNotes {
    public void load(@PathVariable("sheetId") String sheetId, NoteRepository notes,
            @RequestParam(name = AsOfView.PARAM, required = false) String asOf, @RequestParam(name = AsOfView.PREVIEW, required = false) String preview, AsOfView view,
            Out<NotesResponse> out) {
        String id = sheetId.trim();
        out.set(view.read(id, asOf, preview, () -> new NotesResponse(notes.list(id, AsOfView.date(asOf)))));
    }
}
