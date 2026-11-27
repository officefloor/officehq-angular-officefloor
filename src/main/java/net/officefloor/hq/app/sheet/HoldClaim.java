package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Toggle the hold on an OPEN or PENDING claim: a claim not held is held (CLAIM_HELD), a held one is released
 * (CLAIM_RELEASED). A held claim leaves the live totals as a held person's claims do (a figure a statement bound
 * stays in). Any other status is refused and nothing changes. Writes the line naming the claim, then the ROLLUP
 * and TOTALS lines of any figures it moved.
 */
public class HoldClaim {

    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet)
            throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long cid = Claims.id(claimId, "No such claim on this sheet.");
        store.ensure(id);
        String status = store.claimStatus(id, cid);
        if (status == null) {
            throw new InvalidSheetException("No such claim on this sheet.");
        }
        if (!"OPEN".equals(status) && !"PENDING".equals(status)) {
            throw new InvalidSheetException("Only an OPEN or PENDING claim can be held or released; this one is "
                    + status + ".");
        }
        boolean hold = !store.isClaimHeld(id, cid);
        Rollup figures = Rollup.of(id, store);
        if (!store.setClaimHeld(id, cid, hold)) {
            throw new InvalidSheetException("The claim changed meanwhile; reload the sheet.");
        }
        SheetStore.ClaimFacts facts = store.claimFacts(id, cid);
        audit.record(AuditLines.claimLine(store.claimNumber(id, cid), hold ? "CLAIM_HELD" : "CLAIM_RELEASED", id,
                user, "person=" + facts.person(), "amount=" + facts.amount(), "date=" + facts.date()));
        sheet.set(Rollup.record(figures, id, user, store, audit));
    }
}
