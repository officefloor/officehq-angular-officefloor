package net.officefloor.hq.app.person;

import jakarta.validation.Valid;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateTransfer {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid TransferRequest request, Out<TransferRequest> body)
            throws InvalidPersonException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String to = request.toSheet() == null ? "" : request.toSheet().trim();
        if (to.isEmpty()) {
            throw new InvalidPersonException("Enter the id of the sheet to transfer to.");
        }
        body.set(new TransferRequest(request.user().trim(), to));
    }
}
