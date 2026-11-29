package net.officefloor.hq.app.note;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the added note in the audit file, once every rule has let it through. */
public class RecordNoteAdded {
    public void record(@Val ValidNote note, Audit audit) {
        audit.record("NOTE_ADDED sheet=" + note.sheetId() + " by=" + note.user() + " text=" + note.text());
    }
}
