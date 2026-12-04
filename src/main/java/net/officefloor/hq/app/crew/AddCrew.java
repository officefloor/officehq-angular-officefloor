package net.officefloor.hq.app.crew;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** POST /api/sheets/{sheetId}/crews: add a crew with its lead, audit it and answer with it. */
public class AddCrew {
    public void add(@PathVariable("sheetId") String sheetId, @Val CrewRequest request, CrewStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<Crew> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        Crew added = store.add(sheet, request.name(), request.leadId());
        audit.record("CREW_ADDED sheet=" + sheet + " by=" + SignedInUser.name(user) + " name=" + added.name()
                + " lead=" + added.lead());
        response.send(added);
    }
}
