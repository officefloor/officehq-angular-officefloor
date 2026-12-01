package net.officefloor.hq.app.crew;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class ApplyCrewMember {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidCrewMember request, SheetRepository sheets,
            CrewRepository crews, PersonRepository people, Audit audit, Out<CrewsResponse> out)
            throws SheetNotFoundException, InvalidCrewException {
        String id = sheetId.trim();
        sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        CrewResponse crew = crews.list(id).stream().filter(c -> c.name().equalsIgnoreCase(request.crew())).findFirst()
                .orElseThrow(() -> new InvalidCrewException("The sheet has no crew named " + request.crew() + "."));
        String name = people.name(id, request.personId())
                .orElseThrow(() -> new InvalidCrewException("The person is not on the sheet."));
        if (crew.leadId() != null && crew.leadId() == request.personId()) {
            throw new InvalidCrewException(name + " leads the crew.");
        }
        if (crew.members().stream().anyMatch(m -> m.personId() == request.personId())) {
            throw new InvalidCrewException(name + " is already in the crew.");
        }
        long crewId = crews.find(id, crew.name()).orElseThrow();
        crews.addMember(id, crewId, request.personId());
        audit.change("CREW_MEMBER_ADDED", id, request.user(), "crew=" + crew.name(), "name=" + name);
        out.set(new CrewsResponse(crews.list(id)));
    }
}
