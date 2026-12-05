package net.officefloor.hq.app.note;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Adds the note to the sheet, dated the sheet's today, by the signed-in user. The note added goes on. */
public class SaveNote {
    public Note save(@Val ValidNote request, @Val Sheet sheet, HttpServletRequest http, NoteRepository repository) {
        Note n = new Note(sheet.id(), sheet.today(), AuditLine.user(http), request.text());
        repository.add(n);
        return n;
    }
}
