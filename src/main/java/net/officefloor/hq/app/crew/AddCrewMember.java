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

/** Add a person on the sheet to a crew. The crew's lead, or a person already in the crew, is refused; a refusal writes nothing. */
public class AddCrewMember {
    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("crewId") String crewId,
            @RequestBody CrewMemberRequest request, SheetRepository sheets, SettingRepository settings,
            PersonRepository people, CrewRepository crews, Audit audit, net.officefloor.hq.app.Rollup rollup,
            ObjectResponse<List<CrewResponse>> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        settings.refuseViewer(id, by);
        long cid;
        try {
            cid = Long.parseLong(crewId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such crew.");
        }
        String crew = crews.name(id, cid);
        if (crew == null) throw new InvalidSheetException("No such crew.");
        if (request.personId() == null) throw new InvalidSheetException("Choose a person.");
        PersonResponse person = people.find(id, request.personId());
        if (person == null) throw new InvalidSheetException("No such person on this sheet.");
        Long lead = crews.lead(id, cid);
        if (lead != null && lead == person.id())
            throw new InvalidSheetException(person.name() + " is the lead of crew " + crew + ".");
        if (crews.isMember(id, cid, person.id()))
            throw new InvalidSheetException(person.name() + " is already in crew " + crew + ".");
        // a crew is also a pool: its cuts hold down due-totals under the cap
        net.officefloor.hq.app.Rollup.Snapshot before = rollup.snapshot(id);
        crews.addMember(id, cid, person.id());
        audit.record("CREW_MEMBER_ADDED sheet=" + id + " by=" + by + " crew=" + crew + " name=" + person.name());
        rollup.report(id, by, before);
        response.send(crews.list(id));
    }
}
