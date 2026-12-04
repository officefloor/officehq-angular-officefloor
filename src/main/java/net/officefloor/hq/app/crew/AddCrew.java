package net.officefloor.hq.app.crew;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** POST /api/sheets/{sheetId}/crews: add a crew with its lead, audit it and answer with it. */
public class AddCrew {
    public void add(@PathVariable("sheetId") String sheetId, @Val CrewRequest request, CrewStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<Crew> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        // the cap covers a due-total plus the cut total, so a change to the cuts may move due-totals
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Crew added = store.add(sheet, request.name(), request.leadId());
        audit.record("CREW_ADDED sheet=" + sheet + " by=" + SignedInUser.name(user) + " name=" + added.name()
                + " lead=" + added.lead());
        rollup.report(sheet, SignedInUser.name(user), before);
        response.send(added);
    }
}
