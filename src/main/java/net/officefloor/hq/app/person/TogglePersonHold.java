package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Put a person on hold, or take them off it when already held. While held their OPEN claims count in
 * no live total; their SETTLED claims still count. A refused toggle writes nothing.
 */
public class TogglePersonHold {
    public void toggle(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody HoldRequest request, SheetRepository sheets, PersonRepository people, Rollup rollup,
            Audit audit, ObjectResponse<PersonResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        long pid;
        try {
            pid = Long.parseLong(personId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such person.");
        }
        PersonResponse person = people.find(id, pid);
        if (person == null) throw new InvalidSheetException("No such person.");
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        boolean held = !person.held();
        people.hold(id, pid, held);
        audit.record((held ? "PERSON_HELD" : "PERSON_RELEASED") + " sheet=" + id + " by=" + by
                + " name=" + person.name());
        rollup.report(id, by, figuresBefore);
        response.send(people.find(id, pid));
    }
}
