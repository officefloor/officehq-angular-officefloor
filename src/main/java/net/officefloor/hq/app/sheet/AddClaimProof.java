package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Raise a claim's proofs count by one. A SETTLED or VOID claim, or one dated in a closed period, is refused and
 * nothing changes. A proof has a kind, receipt or photo (receipt when none is chosen); any other kind is refused.
 * Writes CLAIM_PROOF_ADDED naming the claim, then proofs=<count>, ending kind=<kind> when a kind was chosen.
 */
public class AddClaimProof {

    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody(required = false) ProofRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String kind = request == null || request.kind() == null ? "" : request.kind().trim();
        if (!kind.isEmpty() && !SheetStore.PROOF_KINDS.contains(kind)) {
            throw new InvalidSheetException("A proof's kind must be one of " + String.join(", ", SheetStore.PROOF_KINDS) + ".");
        }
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
        Integer proofs = store.addClaimProof(id, cid, status, kind.isEmpty() ? "receipt" : kind);
        if (proofs == null) {
            throw new InvalidSheetException("The claim changed meanwhile; reload the sheet.");
        }
        SheetStore.ClaimFacts facts = store.claimFacts(id, cid);
        audit.record(AuditLines.claimLine(store.claimNumber(id, cid), "CLAIM_PROOF_ADDED", id, user,
                "person=" + facts.person(), "amount=" + facts.amount(), "date=" + facts.date())
                + " proofs=" + proofs + (kind.isEmpty() ? "" : " kind=" + kind));
        sheet.set(SheetResponse.of(id, store));
    }
}
