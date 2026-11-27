package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Raise a claim's proofs count by one. A SETTLED or VOID claim, or one dated in a closed period, is refused and
 * nothing changes. Writes CLAIM_PROOF_ADDED naming the claim, ending proofs=<count>.
 */
public class AddClaimProof {

    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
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
        store.checkOpenPeriodOfClaim(id, cid);
        if ("SETTLED".equals(status) || "VOID".equals(status) || "DELETED".equals(status)) {
            throw new InvalidSheetException("A " + status + " claim cannot have a proof added.");
        }
        Integer proofs = store.addClaimProof(id, cid, status);
        if (proofs == null) {
            throw new InvalidSheetException("The claim changed meanwhile; reload the sheet.");
        }
        SheetStore.ClaimFacts facts = store.claimFacts(id, cid);
        audit.record(AuditLines.claimLine(store.claimNumber(id, cid), "CLAIM_PROOF_ADDED", id, user,
                "person=" + facts.person(), "amount=" + facts.amount(), "date=" + facts.date())
                + " proofs=" + proofs);
        sheet.set(SheetResponse.of(id, store));
    }
}
