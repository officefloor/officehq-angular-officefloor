package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Raises the proofs count of a claim of the sheet by one proof of the kind given (receipt or photo; none: receipt),
 * writes CLAIM_PROOF_ADDED (ending {@code proofs=<count>}, then {@code kind=<kind>} when a kind was given) and
 * publishes the sheet. An unknown kind is refused. Refused when the claim is SETTLED or VOID or lies in a closed period.
 */
public class ApplyProof {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ProofRequest request,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet)
            throws InvalidSheetIdException, ClaimNotFoundException, InvalidClaimStatusException, ClosedPeriodException {
        String id = SheetIds.valid(sheetId);
        String chosen = request == null || request.kind() == null ? ""
                : request.kind().trim().toLowerCase(java.util.Locale.ROOT);
        if (!chosen.isEmpty() && !ProofKinds.ALL.contains(chosen)) {
            throw new InvalidClaimStatusException("A proof's kind must be receipt or photo", false);
        }
        long cid = Ids.parse(claimId);
        ClaimStatus current = cid < 0 ? null : repository.claimStatus(id, cid);
        if (current == null) {
            throw new ClaimNotFoundException("No such claim on this sheet");
        }
        repository.lockSheet(id);
        StoredClaim claim = repository.claim(id, cid);
        repository.checkOpenPeriod(id, claim.dueBy());
        int proofs = repository.addProof(id, cid, chosen.isEmpty() ? ProofKinds.RECEIPT : chosen);
        if (proofs < 0) {
            throw new InvalidClaimStatusException("A proof cannot be added to a " + claim.status() + " claim", true);
        }
        audit.claimEvent(id, user, "CLAIM_PROOF_ADDED", claim.person(), claim.amount(), claim.date(), claim.number(),
                " proofs=" + proofs + (chosen.isEmpty() ? "" : " kind=" + chosen));
        sheet.set(repository.find(id));
    }
}
