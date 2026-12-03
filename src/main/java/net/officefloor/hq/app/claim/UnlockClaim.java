package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** DELETE /api/sheets/{sheetId}/claims/{claimId}/lock: cancel a claim's editor, releasing the signed-in user's lock. */
public class UnlockClaim {
    public void unlock(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            ClaimLockStore locks, @RequestHeader(name = SignedInUser.HEADER, required = false) String user,
            ObjectResponse<List<Long>> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id = Ids.parse(claimId, ClaimStore.NO_CLAIM);
        String by = SignedInUser.name(user);
        locks.release(sheet, id, by);
        response.send(locks.heldBy(sheet, by));
    }
}
