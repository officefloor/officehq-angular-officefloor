package net.officefloor.hq.app.voidreason;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** POST /api/sheets/{sheetId}/void-reasons: add a void reason, audit it and answer with it. */
public class AddVoidReason {
    public void add(@PathVariable("sheetId") String sheetId, @Val String reason, VoidReasonStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<VoidReason> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        VoidReason added = store.add(sheet, reason);
        audit.record("VOID_REASON_ADDED sheet=" + sheet + " by=" + SignedInUser.name(user) + " reason="
                + added.reason());
        response.send(added);
    }
}
