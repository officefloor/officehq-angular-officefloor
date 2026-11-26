package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Reminds an OPEN or PENDING claim of the sheet: records the sheet's today as its reminded date, writes REMIND (a
 * claim line) and publishes the sheet. Refused when the claim is in any other status or was already reminded on the
 * sheet's today.
 */
public class ApplyRemind {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, ClaimNotFoundException, InvalidClaimStatusException {
        String id = SheetIds.valid(sheetId);
        long cid = Ids.parse(claimId);
        ClaimStatus current = cid < 0 ? null : repository.claimStatus(id, cid);
        if (current == null) {
            throw new ClaimNotFoundException("No such claim on this sheet");
        }
        repository.lockSheet(id);
        StoredClaim claim = repository.claim(id, cid);
        if (!claim.status().live()) {
            throw new InvalidClaimStatusException("A " + claim.status() + " claim cannot be reminded", true);
        }
        if (!repository.remindClaim(id, cid)) {
            throw new InvalidClaimStatusException("This claim was already reminded today", true);
        }
        audit.claimEvent(id, user, "REMIND", claim.person(), claim.amount(), claim.date(), claim.number(), "");
        sheet.set(repository.find(id));
    }
}
