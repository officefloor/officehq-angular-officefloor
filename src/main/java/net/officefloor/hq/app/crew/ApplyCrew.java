package net.officefloor.hq.app.crew;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.pool.PoolRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class ApplyCrew {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidCrew request, SheetRepository sheets,
            CrewRepository crews, PersonRepository people, PoolRepository pools, Audit audit, Out<CrewsResponse> out)
            throws SheetNotFoundException, InvalidCrewException {
        String id = sheetId.trim();
        sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        String lead = people.name(id, request.leadId())
                .orElseThrow(() -> new InvalidCrewException("The lead is not on the sheet."));
        if (crews.find(id, request.name()).isPresent()) {
            throw new InvalidCrewException("The sheet already has a crew named " + request.name() + ".");
        }
        if (pools.find(id, request.name()).isPresent()) {
            throw new InvalidCrewException("The sheet already has a pool named " + request.name() + ".");
        }
        crews.add(id, request.name(), request.leadId());
        audit.change("CREW_ADDED", id, request.user(), "name=" + request.name(), "lead=" + lead);
        out.set(new CrewsResponse(crews.list(id)));
    }
}
