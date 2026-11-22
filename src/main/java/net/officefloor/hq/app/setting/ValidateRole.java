package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate the assignment of a role on a sheet that exists. */
public class ValidateRole {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody RoleRequest request, SettingsRepository settings,
            SheetRepository sheets, Out<RoleChange> out) throws InvalidSettingException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidSettingException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidSettingException("Sign in first");
        }
        if (settings.isViewer(sheetId, request.user())) {
            throw new InvalidSettingException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(sheetId)) {
            throw new InvalidSettingException(SettingsRepository.ARCHIVED_REFUSED);
        }
        String name = request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidSettingException("A user name is required");
        }
        if (name.length() > 200) {
            throw new InvalidSettingException("A user name is at most 200 characters");
        }
        Role role = Role.parse(request.role())
                .orElseThrow(() -> new InvalidSettingException("The role must be clerk, steward, viewer or restricted"));
        out.set(new RoleChange(id, request.user().trim(), name, role));
    }
}
