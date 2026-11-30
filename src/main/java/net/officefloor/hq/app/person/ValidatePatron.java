package net.officefloor.hq.app.person;

import org.springframework.web.bind.annotation.PathVariable;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import jakarta.validation.Valid;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidatePatron {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings, @RequestBody @Valid PatronRequest request, Out<PatronRequest> body)
            throws InvalidPersonException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        if (request.patronId() == null) {
            throw new InvalidPersonException("Pick a person to name as patron.");
        }
        body.set(new PatronRequest(request.user().trim(), request.patronId()));
    }
}
