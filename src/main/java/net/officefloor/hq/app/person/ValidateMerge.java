package net.officefloor.hq.app.person;

import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks a merge before anything is written: a loaded sheet, a signed-in steward and a person chosen to merge into. */
public class ValidateMerge {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody MergeRequest request,
            SettingRepository settings, PersonRepository repository, Out<ValidMerge> body) throws InvalidPersonException {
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
            throw new InvalidPersonException("Only a steward can merge people on this sheet.");
        }
        if (request.intoId() == null) {
            throw new InvalidPersonException("Choose the person to merge into.");
        }
        body.set(new ValidMerge(id, by, request.intoId()));
    }
}
