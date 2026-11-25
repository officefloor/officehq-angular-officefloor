package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/** Releases the user's lock on a claim of the sheet (cancelling its editor) and publishes the sheet. */
public class ApplyClaimUnlock {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException {
        String id = SheetIds.valid(sheetId);
        long cid = Ids.parse(claimId);
        repository.unlockClaim(id, cid, user == null ? "" : user.trim());
        sheet.set(repository.find(id));
    }
}
