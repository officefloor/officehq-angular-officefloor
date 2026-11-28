package net.officefloor.hq.app.crew;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Add a crew to the sheet (name trimmed, not blank, unique on the sheet, and not the name of a pool: a crew is also a pool) with a lead on the sheet. A refusal writes nothing. */
public class AddCrew {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody CrewRequest request,
            SheetRepository sheets, SettingRepository settings, PersonRepository people, CrewRepository crews,
            Audit audit, net.officefloor.hq.app.Rollup rollup, ObjectResponse<List<CrewResponse>> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        settings.refuseViewer(id, by);
        String name = request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) throw new InvalidSheetException("Enter a crew name.");
        if (name.length() > 200) throw new InvalidSheetException("The crew name is too long.");
        if (crews.has(id, name)) throw new InvalidSheetException("There is already a crew named " + name + ".");
        if (crews.hasPool(id, name))
            throw new InvalidSheetException("There is already a pool named " + name + ": a crew is also a pool.");
        if (request.leadId() == null) throw new InvalidSheetException("Choose a lead.");
        PersonResponse lead = people.find(id, request.leadId());
        if (lead == null) throw new InvalidSheetException("No such person on this sheet.");
        // a crew is also a pool: its cuts hold down due-totals under the cap
        net.officefloor.hq.app.Rollup.Snapshot before = rollup.snapshot(id);
        crews.add(id, name, lead.id());
        audit.record("CREW_ADDED sheet=" + id + " by=" + by + " name=" + name + " lead=" + lead.name());
        rollup.report(id, by, before);
        response.send(crews.list(id));
    }
}
