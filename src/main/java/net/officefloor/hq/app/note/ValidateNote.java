package net.officefloor.hq.app.note;

import jakarta.validation.Valid;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateNote {
    static final int TEXT_MAX = 2000;

    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid NoteRequest request, Out<ValidNote> body)
            throws InvalidNoteException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String text = request.text() == null ? "" : request.text().trim();
        if (text.isEmpty()) {
            throw new InvalidNoteException("Write the note's text.");
        }
        if (text.length() > TEXT_MAX) {
            throw new InvalidNoteException("The note is too long.");
        }
        body.set(new ValidNote(request.user().trim(), text));
    }
}
