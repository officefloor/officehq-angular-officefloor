package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.setting.Role;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and check a request to clone a sheet that exists: only a steward may, and only to a sheet never used. */
public class ValidateSheetClone {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody SheetCloneRequest request,
            SheetRepository sheets, SettingsRepository settings, Out<SheetClone> out)
            throws InvalidSheetRequestException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidSheetRequestException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidSheetRequestException("Sign in first");
        }
        String user = request.user().trim();
        if (settings.roleOf(id, user) != Role.STEWARD) {
            throw new InvalidSheetRequestException("Only a steward can clone the sheet");
        }
        String to = request.to() == null ? "" : request.to().trim();
        if (to.isEmpty()) {
            throw new InvalidSheetRequestException("Enter the id of the sheet to clone to");
        }
        if (to.length() > 200) {
            throw new InvalidSheetRequestException("That sheet id is too long");
        }
        if (to.equals(id) || sheets.find(to).isPresent()) {
            throw new InvalidSheetRequestException("The sheet " + to + " is already in use: clone to a new sheet id");
        }
        out.set(new SheetClone(id, user, to));
    }
}
