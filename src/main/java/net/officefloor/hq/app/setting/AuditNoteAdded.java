package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the note in the audit file (once it is written). */
public class AuditNoteAdded {

    public void audit(@Val NoteText note, @Val Sheet sheet, HttpServletRequest http, Audit audit) {
        audit.change("NOTE_ADDED", sheet.getId(), Audit.user(http), "text=" + note.text());
    }
}
