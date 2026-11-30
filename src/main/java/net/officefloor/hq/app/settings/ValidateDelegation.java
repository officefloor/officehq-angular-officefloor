package net.officefloor.hq.app.settings;

import jakarta.validation.Valid;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateDelegation {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid DelegateRequest request, Out<ValidDelegation> body)
            throws InvalidSettingException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String name = request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidSettingException("Type the user name to delegate the steward role to.");
        }
        if (name.length() > 255) {
            throw new InvalidSettingException("The user name is too long.");
        }
        body.set(new ValidDelegation(request.user().trim(), name, blank(request.from()), blank(request.to())));
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
