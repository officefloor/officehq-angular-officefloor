package net.officefloor.hq.app.person;

import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks an undo of a merge before anything is written: a loaded sheet and a signed-in steward. */
public class ValidateMergeUndo {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody MergeUndoRequest request,
            SettingRepository settings, PersonRepository repository, Out<ValidMergeUndo> body) throws InvalidPersonException {
        ViewerGuard.refuse(settings, sheetId, request == null ? null : request.user(), InvalidPersonException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPersonException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidPersonException("Load the sheet first.");
        }
        if (!SettingRepository.STEWARD.equals(settings.roleOf(id, by))) {
            throw new InvalidPersonException("Only a steward can undo a merge.");
        }
        body.set(new ValidMergeUndo(id, by));
    }
}
