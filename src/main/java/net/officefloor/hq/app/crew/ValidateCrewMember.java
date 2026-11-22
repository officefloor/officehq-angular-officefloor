package net.officefloor.hq.app.crew;

import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a crew member: a crew and person of the sheet, the person neither its lead nor already in it. */
public class ValidateCrewMember {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody CrewMemberRequest request,
            SettingsRepository settings, SheetRepository sheets, CrewRepository crews, Out<CrewMemberChange> out)
            throws InvalidCrewException {
        String id = CrewRules.sheet(sheetId, request == null ? null : request.user(), settings, sheets);
        String crew = request.crew() == null ? "" : request.crew().trim();
        if (crew.isEmpty() || !crews.exists(id, crew)) {
            throw new InvalidCrewException("There is no crew " + crew);
        }
        long personId = CrewRules.person(id, request.personId(), crews);
        String name = crews.personName(id, personId).orElse("");
        Long lead = crews.leadOf(id, crew).orElse(null);
        if (lead != null && personId == lead) {
            throw new InvalidCrewException(name + " is the crew's lead");
        }
        if (crews.isMember(id, crew, personId)) {
            throw new InvalidCrewException(name + " is already in the crew");
        }
        out.set(new CrewMemberChange(id, request.user().trim(), crew, personId, name));
    }
}
