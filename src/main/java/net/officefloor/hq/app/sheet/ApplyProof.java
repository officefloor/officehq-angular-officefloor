package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Raises the proofs count of a claim of the sheet by one, writes CLAIM_PROOF_ADDED (ending {@code proofs=<count>}) and
 * publishes the sheet. Refused when the claim is SETTLED or VOID or lies in a closed period.
 */
public class ApplyProof {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet)
            throws InvalidSheetIdException, ClaimNotFoundException, InvalidClaimStatusException, ClosedPeriodException {
        String id = SheetIds.valid(sheetId);
        long cid = Ids.parse(claimId);
        ClaimStatus current = cid < 0 ? null : repository.claimStatus(id, cid);
        if (current == null) {
            throw new ClaimNotFoundException("No such claim on this sheet");
        }
        repository.lockSheet(id);
        StoredClaim claim = repository.claim(id, cid);
        repository.checkOpenPeriod(id, claim.dueBy());
        int proofs = repository.addProof(id, cid);
        if (proofs < 0) {
            throw new InvalidClaimStatusException("A proof cannot be added to a " + claim.status() + " claim", true);
        }
        audit.claimEvent(id, user, "CLAIM_PROOF_ADDED", claim.person(), claim.amount(), claim.date(), claim.number(),
                " proofs=" + proofs);
        sheet.set(repository.find(id));
    }
}
