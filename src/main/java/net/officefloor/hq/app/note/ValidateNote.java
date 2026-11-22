package net.officefloor.hq.app.note;

import net.officefloor.hq.app.setting.InvalidSettingException;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a note for a sheet that exists and can be changed by the user: non-blank text (trimmed). */
public class ValidateNote {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody NoteRequest request,
            SettingsRepository settings, SheetRepository sheets, Out<NoteChange> out) throws InvalidSettingException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidSettingException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidSettingException("Sign in first");
        }
        String user = request.user().trim();
        if (settings.isArchived(id)) {
            throw new InvalidSettingException(SettingsRepository.ARCHIVED_REFUSED);
        }
        if (settings.isViewer(id, user)) {
            throw new InvalidSettingException(SettingsRepository.VIEWER_REFUSED);
        }
        String text = request.text() == null ? "" : request.text().trim();
        if (text.isEmpty()) {
            throw new InvalidSettingException("Type a note");
        }
        if (text.length() > 1000) {
            throw new InvalidSettingException("A note is at most 1000 characters");
        }
        out.set(new NoteChange(id, user, text));
    }
}
