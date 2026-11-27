package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Waive an OPEN or PENDING claim's late charge; only a steward may. A waived claim bears no late charge from then
 * on, whatever its overdue state. Anyone else, any other status or a claim already waived is refused and nothing
 * changes. Writes CLAIM_WAIVED naming the claim, then the ROLLUP and TOTALS lines of any figures it moved.
 */
public class WaiveClaim {

    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet)
            throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long cid = Claims.id(claimId, "No such claim on this sheet.");
        store.ensure(id);
        String by = user == null ? null : user.trim();
        if (!"steward".equals(store.role(id, by))) {
            throw new InvalidSheetException("Only a steward may waive a claim's late charge.");
        }
        String status = store.claimStatus(id, cid);
        if (status == null) {
            throw new InvalidSheetException("No such claim on this sheet.");
        }
        if (!"OPEN".equals(status) && !"PENDING".equals(status)) {
            throw new InvalidSheetException("Only an OPEN or PENDING claim's late charge can be waived; this one is "
                    + status + ".");
        }
        if (store.isWaived(id, cid)) {
            throw new InvalidSheetException("This claim's late charge is already waived.");
        }
        Rollup figures = Rollup.of(id, store);
        if (!store.waiveClaim(id, cid)) {
            throw new InvalidSheetException("The claim changed meanwhile; reload the sheet.");
        }
        SheetStore.ClaimFacts facts = store.claimFacts(id, cid);
        audit.record(AuditLines.claimLine(store.claimNumber(id, cid), "CLAIM_WAIVED", id, user,
                "person=" + facts.person(), "amount=" + facts.amount(), "date=" + facts.date()));
        sheet.set(Rollup.record(figures, id, user, store, audit));
    }
}
