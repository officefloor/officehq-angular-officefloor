package net.officefloor.hq.app.settings;

import jakarta.validation.Valid;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateVoidReason {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid VoidReasonRequest request, Out<ValidVoidReason> body)
            throws InvalidSettingException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String reason = request.reason() == null ? "" : request.reason().trim();
        if (reason.isEmpty()) {
            throw new InvalidSettingException("Give the void reason's text.");
        }
        body.set(new ValidVoidReason(request.user().trim(), reason));
    }
}
