package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Add a person to a crew. An unknown crew or person, the crew's lead, or a person already in the crew is refused and
 * nothing changes. Writes CREW_MEMBER_ADDED crew= name=.
 */
public class AddCrewMember {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody CrewMemberRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        store.ensure(id);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String crew = request == null || request.crew() == null ? "" : request.crew().strip();
        Long lead = crew.isEmpty() ? null : store.crewLead(id, crew);
        if (lead == null) {
            throw new InvalidSheetException("There is no such crew.");
        }
        if (request.personId() == null) {
            throw new InvalidSheetException("Choose a person.");
        }
        String person = store.findPersonName(id, request.personId());
        if (person == null) {
            throw new InvalidSheetException("There is no such person.");
        }
        if (lead.longValue() == request.personId().longValue()) {
            throw new InvalidSheetException(person + " is the lead of crew " + crew + ".");
        }
        Rollup before = Rollup.of(id, store); // with a cap, the crew's cuts move the due-totals
        if (!store.addCrewMember(id, crew, request.personId())) {
            throw new InvalidSheetException(person + " is already in crew " + crew + ".");
        }
        audit.record(AuditLines.line("CREW_MEMBER_ADDED", id, user, "crew=" + crew, "name=" + person.strip()));
        sheet.set(Rollup.record(before, id, user, store, audit));
    }
}
