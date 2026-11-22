package net.officefloor.hq.app.note;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Store the note and record it. */
public class ApplyNote {
    public void apply(@Val NoteChange change, NoteRepository repository, Audit audit) {
        repository.add(change.sheetId(), change.user(), change.text());
        audit.record("NOTE_ADDED sheet=" + change.sheetId() + " by=" + change.user() + " text=" + change.text());
    }
}
