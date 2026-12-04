package net.officefloor.hq.app.note;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** POST /api/sheets/{sheetId}/notes: add a note dated the sheet's today, audit it and answer with it. */
public class AddNote {
    public void add(@PathVariable("sheetId") String sheetId, @Val String text, NoteStore store, SheetStore sheets,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<Note> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        Note added = store.add(sheet, sheets.today(sheet), by, text);
        audit.record("NOTE_ADDED sheet=" + sheet + " by=" + by + " text=" + added.text());
        response.send(added);
    }
}
