package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** GET /api/sheets/{sheetId}/claim-locks: the ids of the claims whose editor the signed-in user holds open. */
public class ListClaimLocks {
    public void list(@PathVariable("sheetId") String sheetId, ClaimLockStore locks,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user,
            ObjectResponse<List<Long>> response) throws InvalidSheetRequestException {
        response.send(locks.heldBy(SheetIds.check(sheetId), SignedInUser.name(user)));
    }
}
