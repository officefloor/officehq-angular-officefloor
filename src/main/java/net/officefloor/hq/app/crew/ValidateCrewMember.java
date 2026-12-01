package net.officefloor.hq.app.crew;

import jakarta.validation.Valid;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateCrewMember {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid CrewMemberRequest request, Out<ValidCrewMember> body)
            throws InvalidCrewException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String crew = request.crew() == null ? "" : request.crew().trim();
        if (crew.isEmpty()) {
            throw new InvalidCrewException("Name the crew to add the member to.");
        }
        if (request.personId() == null) {
            throw new InvalidCrewException("Choose the person to add to the crew.");
        }
        body.set(new ValidCrewMember(request.user().trim(), crew, request.personId()));
    }
}
