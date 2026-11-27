package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Add a crew (name trimmed) with a lead chosen from the people. A blank name, one already a crew or a pool on the sheet (a crew is a pool too), or an
 * unknown lead is refused and nothing changes. Writes CREW_ADDED name= lead=.
 */
public class AddCrew {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody CrewRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        store.ensure(id);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String name = request == null || request.name() == null ? "" : request.name().strip();
        if (name.isEmpty()) {
            throw new InvalidSheetException("A crew name is required.");
        }
        if (name.length() > 200) {
            throw new InvalidSheetException("A crew name must be at most 200 characters.");
        }
        if (request.leadId() == null) {
            throw new InvalidSheetException("Choose a lead.");
        }
        String lead = store.findPersonName(id, request.leadId());
        if (lead == null) {
            throw new InvalidSheetException("There is no such person.");
        }
        if (store.poolExists(id, name)) {
            throw new InvalidSheetException("\"" + name + "\" is already a pool.");
        }
        Rollup before = Rollup.of(id, store); // with a cap, the crew's cuts move the due-totals
        if (!store.addCrew(id, name, request.leadId())) {
            throw new InvalidSheetException("\"" + name + "\" is already a crew.");
        }
        audit.record(AuditLines.line("CREW_ADDED", id, user, "name=" + name, "lead=" + lead.strip()));
        sheet.set(Rollup.record(before, id, user, store, audit));
    }
}
