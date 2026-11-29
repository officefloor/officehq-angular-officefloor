package net.officefloor.hq.app.person;

import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a transfer before anything is written: a loaded sheet, a signed-in steward, and another sheet's
 * id that is not archived (an id never used starts an empty sheet, as loading it would).
 */
public class ValidateTransfer {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody TransferRequest request,
            SettingRepository settings, PersonRepository repository, Out<ValidTransfer> body) throws InvalidPersonException {
        ViewerGuard.refuse(settings, sheetId, request == null ? null : request.user(), InvalidPersonException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String to = request == null || request.toSheet() == null ? "" : request.toSheet().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPersonException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidPersonException("Load the sheet first.");
        }
        if (!SettingRepository.STEWARD.equals(settings.roleOf(id, by))) {
            throw new InvalidPersonException("Only a steward can transfer people from this sheet.");
        }
        if (to.isEmpty()) {
            throw new InvalidPersonException("Enter the id of the sheet to transfer to.");
        }
        if (to.equals(id)) {
            throw new InvalidPersonException("A person cannot be transferred to the sheet they are on.");
        }
        if (to.length() > 200) {
            throw new InvalidPersonException("Enter a sheet id of at most 200 characters.");
        }
        if (settings.isArchived(to)) {
            throw new InvalidPersonException("Sheet " + to + " is archived: no one can be transferred to it.");
        }
        body.set(new ValidTransfer(id, by, to));
    }
}
