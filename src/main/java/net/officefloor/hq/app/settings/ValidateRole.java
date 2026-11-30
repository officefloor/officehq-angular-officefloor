package net.officefloor.hq.app.settings;

import jakarta.validation.Valid;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateRole {
    public void validate(@RequestBody @Valid RoleRequest request, Out<ValidRole> body) throws InvalidSettingException {
        String name = request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidSettingException("Type the user name to give a role.");
        }
        if (name.length() > 255) {
            throw new InvalidSettingException("The user name is too long.");
        }
        String role = request.role() == null ? "" : request.role().trim();
        if (!SettingsRepository.CLERK.equals(role) && !SettingsRepository.STEWARD.equals(role)) {
            throw new InvalidSettingException("The role must be clerk or steward.");
        }
        body.set(new ValidRole(request.user().trim(), name, role));
    }
}
