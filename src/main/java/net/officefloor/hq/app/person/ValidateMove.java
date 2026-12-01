package net.officefloor.hq.app.person;

import jakarta.validation.Valid;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateMove {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid MoveRequest request, Out<MoveRequest> body)
            throws InvalidPersonException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String direction = request.direction() == null ? "" : request.direction().trim().toLowerCase();
        if (!direction.equals("up") && !direction.equals("down")) {
            throw new InvalidPersonException("Move the person up or down.");
        }
        body.set(new MoveRequest(request.user().trim(), direction));
    }
}
