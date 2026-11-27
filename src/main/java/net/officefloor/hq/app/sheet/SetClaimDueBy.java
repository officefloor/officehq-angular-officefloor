package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Set a DRAFT, OPEN or PENDING claim's due-by directly; only a steward may. The due-by set stays as set: a holiday
 * added later does not move it. Overdue, the late charge, grace and the claim's period follow it. A claim whose
 * due-by is, or would be, in a closed period is refused and nothing changes. Writes CLAIM_DUE_BY_SET ending
 * old= new=, then the ROLLUP and TOTALS lines of any figures it moved.
 */
public class SetClaimDueBy {

    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody RedateRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet)
            throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long cid = Claims.id(claimId, "No such claim on this sheet.");
        LocalDate date = RedateClaim.date(request);
        store.ensure(id);
        String by = user == null ? null : user.trim();
        if (!"steward".equals(store.role(id, by))) {
            throw new InvalidSheetException("Only a steward may set a claim's due-by.");
        }
        String status = store.claimStatus(id, cid);
        if (status == null) {
            throw new InvalidSheetException("No such claim on this sheet.");
        }
        if (!"DRAFT".equals(status) && !"OPEN".equals(status) && !"PENDING".equals(status)) {
            throw new InvalidSheetException("Only a DRAFT, OPEN or PENDING claim can have its due-by set; this one is "
                    + status + ".");
        }
        LocalDate old = store.claimDueBy(id, cid);
        store.checkOpenPeriodOfClaim(id, cid);
        store.checkOpenPeriod(id, date);
        Rollup figures = Rollup.of(id, store);
        if (!store.setClaimDueBy(id, cid, status, date)) {
            throw new InvalidSheetException("The claim changed meanwhile; reload the sheet.");
        }
        SheetStore.ClaimFacts facts = store.claimFacts(id, cid);
        audit.record(AuditLines.claimLine(store.claimNumber(id, cid), "CLAIM_DUE_BY_SET", id, user,
                "person=" + facts.person(), "amount=" + facts.amount(), "date=" + facts.date())
                + " old=" + old + " new=" + date);
        sheet.set(Rollup.record(figures, id, user, store, audit));
    }
}
