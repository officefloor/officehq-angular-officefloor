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

/** POST /api/sheets/{sheetId}/crews: add a crew by name (trimmed) with a lead from the sheet's people;
 *  a blank name, one already used on the sheet, a pool's name, or no lead is refused. A crew is also
 *  listed among the pools (see PoolStore). Writes CREW_ADDED; returns the
 *  sheet's crews. */
public class AddCrew {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody CrewRequest request, SheetStore sheets,
            SettingsStore settings, PersonStore people, CrewStore store, Audit audit,
            ObjectResponse<List<Crew>> response) throws InvalidCrewException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String name = request == null || request.name() == null ? "" : request.name().trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        CrewGuard.check(sheet, user, sheets, settings);
        if (name.isEmpty()) throw new InvalidCrewException("Enter a crew name.");
        if (name.length() > 200) throw new InvalidCrewException("A crew name is at most 200 characters.");
        Person lead = request.leadId() == null ? null : people.find(sheet, request.leadId());
        if (lead == null) throw new InvalidCrewException("Choose a lead.");
        if (!store.add(sheet, name, lead.id(), user)) throw new InvalidCrewException(name + " is already a crew.");
        audit.change("CREW_ADDED", sheet, user, "name=" + name, "lead=" + lead.name());
        response.send(store.list(sheet));
    }
}
