package net.officefloor.hq.app.note;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Stores the new note, made on the sheet's today, and publishes it as stored. */
public class SaveNote {
    public void save(@Val ValidNote note, NoteRepository repository, Out<NoteResponse> saved) {
        saved.set(repository.add(note.sheetId(), note.text(), note.user()));
    }
}
