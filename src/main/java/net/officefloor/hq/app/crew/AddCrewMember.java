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

/** POST /api/sheets/{sheetId}/crew-members: add a person to a crew, audit it and answer with the member. */
public class AddCrewMember {
    public void add(@PathVariable("sheetId") String sheetId, @Val CrewMemberRequest request, CrewStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<CrewMember> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        // the cap covers a due-total plus the cut total, so a change to the cuts may move due-totals
        Rollup.Snapshot before = rollup.snapshot(sheet);
        CrewMember added = store.addMember(sheet, request.crew(), request.personId());
        audit.record("CREW_MEMBER_ADDED sheet=" + sheet + " by=" + SignedInUser.name(user) + " crew="
                + request.crew() + " name=" + added.name());
        rollup.report(sheet, SignedInUser.name(user), before);
        response.send(added);
    }
}
