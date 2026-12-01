package net.officefloor.hq.app.crew;

import jakarta.validation.Valid;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateCrew {
    static final int NAME_MAX = 200;

    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid CrewRequest request, Out<ValidCrew> body)
            throws InvalidCrewException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String name = request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidCrewException("Give the crew a name.");
        }
        if (name.length() > NAME_MAX) {
            throw new InvalidCrewException("The crew's name is too long.");
        }
        if (request.leadId() == null) {
            throw new InvalidCrewException("Choose the crew's lead.");
        }
        body.set(new ValidCrew(request.user().trim(), name, request.leadId()));
    }
}
