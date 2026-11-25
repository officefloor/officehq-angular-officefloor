package net.officefloor.hq.app.crew;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/crews/{name}/members: add a person to a crew; the crew's lead, or a
 *  person already in it, is refused. Writes CREW_MEMBER_ADDED; returns the sheet's crews. */
public class AddCrewMember {
    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("name") String name,
            @RequestBody CrewMemberRequest request, SheetStore sheets, SettingsStore settings, PersonStore people,
            CrewStore store, Audit audit, ObjectResponse<List<Crew>> response) throws InvalidCrewException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String crew = name == null ? "" : name.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        CrewGuard.check(sheet, user, sheets, settings);
        Long crewId = store.find(sheet, crew);
        if (crewId == null) throw new InvalidCrewException("There is no crew " + crew + ".");
        Person person = request.personId() == null ? null : people.find(sheet, request.personId());
        if (person == null) throw new InvalidCrewException("Choose a person.");
        store.addMember(crewId, crew, person.id(), person.name(), user);
        audit.change("CREW_MEMBER_ADDED", sheet, user, "crew=" + crew, "name=" + person.name());
        response.send(store.list(sheet));
    }
}
