package net.officefloor.hq.app.person;

import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a request to move a person up or down the list of a sheet that exists. */
public class ValidateMove {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody MoveRequest request, SettingsRepository settings,
            SheetRepository sheets, Out<MoveChange> out) throws InvalidPersonException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidPersonException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidPersonException("Sign in first");
        }
        if (settings.isViewer(id, request.user())) {
            throw new InvalidPersonException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(id)) {
            throw new InvalidPersonException(SettingsRepository.ARCHIVED_REFUSED);
        }
        String direction = request.direction() == null ? "" : request.direction().trim();
        if (!direction.equals("up") && !direction.equals("down")) {
            throw new InvalidPersonException("Move the person up or down");
        }
        out.set(new MoveChange(id, request.user().trim(), direction.equals("up")));
    }
}
