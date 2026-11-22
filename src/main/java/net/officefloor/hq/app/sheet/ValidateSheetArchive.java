package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.setting.Role;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and check a request to archive a sheet that exists: only a steward may, and only once. */
public class ValidateSheetArchive {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody SheetLoadRequest request,
            SheetRepository sheets, SettingsRepository settings, Out<SheetArchive> out)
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
            throw new InvalidSheetRequestException("Only a steward can archive the sheet");
        }
        if (settings.isArchived(id)) {
            throw new InvalidSheetRequestException("The sheet is already archived");
        }
        out.set(new SheetArchive(id, user));
    }
}
