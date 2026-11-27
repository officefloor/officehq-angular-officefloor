package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Open a claim's editor: lock the claim for the user until the editor is saved or cancelled, or the sheet's
 * today changes. A viewer, an archived sheet, a claim that cannot be edited (not a draft, or dated in a closed
 * period) or a claim locked by another user is refused, and no lock is taken. Writes nothing to the audit file.
 */
public class LockClaim {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long cid = Claims.id(claimId, "No such claim on this sheet.");
        store.ensure(id);
        String status = store.claimStatus(id, cid);
        if (status == null) {
            throw new InvalidSheetException("No such claim on this sheet.");
        }
        if (!"DRAFT".equals(status)) {
            throw new InvalidSheetException("A " + status + " claim cannot be edited; only a draft can.");
        }
        store.checkOpenPeriod(id, store.claimDate(id, cid));
        String who = user == null ? "" : user.trim();
        if (!store.lockClaim(id, cid, who)) {
            throw new InvalidSheetException("The claim is being edited by " + store.claimLockedBy(id, cid) + ".");
        }
        sheet.set(SheetResponse.of(id, store));
    }
}
