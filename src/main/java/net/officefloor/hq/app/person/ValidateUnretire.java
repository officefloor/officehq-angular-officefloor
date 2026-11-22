package net.officefloor.hq.app.person;

import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a request to unretire a person on a sheet that exists. */
public class ValidateUnretire {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody UnretireRequest request,
            SettingsRepository settings, SheetRepository sheets, Out<UnretireChange> out) throws InvalidPersonException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidPersonException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidPersonException("Sign in first");
        }
        if (settings.isViewer(sheetId, request.user())) {
            throw new InvalidPersonException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(sheetId)) {
            throw new InvalidPersonException(SettingsRepository.ARCHIVED_REFUSED);
        }
        out.set(new UnretireChange(id, request.user().trim()));
    }
}
