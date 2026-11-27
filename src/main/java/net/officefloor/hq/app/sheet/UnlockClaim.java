package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** Cancel a claim's editor: release the user's lock on the claim (a lock held by another user is kept). */
public class UnlockClaim {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        long cid = Claims.id(claimId, "No such claim on this sheet.");
        store.ensure(id);
        store.unlockClaim(id, cid, user == null ? "" : user.trim());
        sheet.set(SheetResponse.of(id, store));
    }
}
