package net.officefloor.hq.app.settings;

import org.springframework.web.bind.annotation.PathVariable;
import jakarta.validation.Valid;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateRole {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings, @RequestBody @Valid RoleRequest request, Out<ValidRole> body) throws InvalidSettingException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String name = request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidSettingException("Type the user name to give a role.");
        }
        if (name.length() > 255) {
            throw new InvalidSettingException("The user name is too long.");
        }
        String role = request.role() == null ? "" : request.role().trim();
        if (!SettingsRepository.CLERK.equals(role) && !SettingsRepository.STEWARD.equals(role)
                && !SettingsRepository.VIEWER.equals(role) && !SettingsRepository.RESTRICTED.equals(role)) {
            throw new InvalidSettingException("The role must be clerk, steward, viewer or restricted.");
        }
        body.set(new ValidRole(request.user().trim(), name, role));
    }
}
