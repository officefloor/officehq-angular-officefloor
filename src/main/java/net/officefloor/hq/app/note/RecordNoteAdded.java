package net.officefloor.hq.app.note;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the note just added (NOTE_ADDED text); the note goes on to the next step. */
public class RecordNoteAdded {
    public Note record(@Parameter Note n, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("NOTE_ADDED", n.sheetId(), AuditLine.user(request), "text=" + n.text()));
        return n;
    }
}
