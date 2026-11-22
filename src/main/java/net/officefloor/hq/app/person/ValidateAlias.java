package net.officefloor.hq.app.person;

import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a request to give a person an alias on a sheet that exists: the alias is not blank. */
public class ValidateAlias {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody AliasRequest request, SettingsRepository settings,
            SheetRepository sheets, Out<AliasChange> out) throws InvalidPersonException {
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
        String alias = request.alias() == null ? "" : request.alias().trim();
        if (alias.isEmpty()) {
            throw new InvalidPersonException("An alias is required");
        }
        if (alias.length() > 200) {
            throw new InvalidPersonException("An alias is at most 200 characters");
        }
        out.set(new AliasChange(id, request.user().trim(), alias));
    }
}
