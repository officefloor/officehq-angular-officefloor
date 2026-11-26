package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Toggles the hold of an OPEN or PENDING claim of the sheet: holds it (CLAIM_HELD) or releases it (CLAIM_RELEASED),
 * then writes the rollup of any totals that moved and publishes the sheet. A held claim leaves the live totals as a
 * held person's claims do (a figure bound by a statement stays in). Refused, writing nothing, for any other status.
 */
public class ApplyClaimHold {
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
        StoredClaim claim = repository.claim(id, cid);
        if (!claim.status().live()) {
            throw new InvalidClaimStatusException("A " + claim.status() + " claim cannot be held or released", true);
        }
        Sheet before = repository.find(id);
        boolean held = repository.toggleClaimHeld(id, cid);
        audit.claimEvent(id, user, held ? "CLAIM_HELD" : "CLAIM_RELEASED", claim.person(), claim.amount(),
                claim.date(), claim.number(), "");
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
