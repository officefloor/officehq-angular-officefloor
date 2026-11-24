package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetNote;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/** Add the note to the sheet, by the signed-in user, dated the sheet's today. */
public class ApplyNote {

    public void apply(@Val NoteText note, @Val Sheet sheet, HttpServletRequest http, SheetRepository sheets) {
        sheet.addNote(new SheetNote(note.text(), Audit.user(http), sheet.getToday()));
        sheets.saveAndFlush(sheet);
    }
}
