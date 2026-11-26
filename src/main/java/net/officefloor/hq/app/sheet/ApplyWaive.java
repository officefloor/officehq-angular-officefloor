package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Waives the late charge of an OPEN or PENDING claim of the sheet (a steward only): the claim bears no late charge
 * from then on. Writes CLAIM_WAIVED naming the claim, then the rollup of
 * the figures it moved, and publishes the sheet. Refused, writing nothing, when the user
 * is not a steward, the claim is in any other status, or its late charge is already waived.
 */
public class ApplyWaive {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, ClaimNotFoundException, InvalidClaimStatusException {
        String id = SheetIds.valid(sheetId);
        long cid = Ids.parse(claimId);
        repository.lockSheet(id);
        ClaimStatus current = cid < 0 ? null : repository.claimStatus(id, cid);
        if (current == null) {
            throw new ClaimNotFoundException("No such claim on this sheet");
        }
        String by = user == null ? "" : user.trim();
        if (!"steward".equals(repository.role(id, by))) {
            throw new InvalidClaimStatusException("Only a steward can waive a late charge", true);
        }
        StoredClaim claim = repository.claim(id, cid);
        if (!claim.status().live()) {
            throw new InvalidClaimStatusException("A " + claim.status() + " claim's late charge cannot be waived", true);
        }
        Sheet before = repository.find(id);
        if (!repository.waiveClaim(id, cid)) {
            throw new InvalidClaimStatusException("This claim's late charge is already waived", true);
        }
        audit.claimEvent(id, user, "CLAIM_WAIVED", claim.person(), claim.amount(), claim.date(), claim.number(), "");
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
