package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a clone before anything is written: a loaded sheet, a signed-in steward, and the id of another
 * sheet that was never used (a sheet that exists, even empty, is refused).
 */
public class ValidateClone {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody CloneRequest request,
            SettingRepository settings, Out<ValidClone> body) throws InvalidSheetException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String to = request == null || request.toSheet() == null ? "" : request.toSheet().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidSheetException("Sign in first.");
        }
        if (id.isEmpty() || !settings.sheetExists(id)) {
            throw new InvalidSheetException("Load the sheet first.");
        }
        ViewerGuard.refuse(settings, id, by, InvalidSheetException::new);
        if (!SettingRepository.STEWARD.equals(settings.roleOf(id, by))) {
            throw new InvalidSheetException("Only a steward can clone the sheet.");
        }
        if (to.isEmpty()) {
            throw new InvalidSheetException("Enter the id of the sheet to clone to.");
        }
        if (to.length() > 200) {
            throw new InvalidSheetException("Enter a sheet id of at most 200 characters.");
        }
        if (to.equals(id) || settings.sheetExists(to)) {
            throw new InvalidSheetException("Sheet " + to + " is already in use: a sheet can only be cloned to one never used.");
        }
        body.set(new ValidClone(id, by, to));
    }
}
