package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Remind an OPEN or PENDING claim: the claim's reminded date becomes the sheet's today and REMIND is written,
 * naming the claim like every claim line. A claim can be reminded once per sheet-today; a second reminder on the
 * same day, a claim in any other status, a viewer or an archived sheet is refused and nothing is written.
 * When the sheet has an escalation gap and the claim's previous reminder was at least that many days before the
 * sheet's today, the claim is escalated: ESCALATE, naming the claim, is written after REMIND, once per claim ever.
 */
public class RemindClaim {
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
        if (!"OPEN".equals(status) && !"PENDING".equals(status)) {
            throw new InvalidSheetException("Only an OPEN or PENDING claim can be reminded; this one is " + status + ".");
        }
        LocalDate today = store.today(id);
        LocalDate previous = store.claimReminded(id, cid);
        if (!store.remindClaim(id, cid, today)) {
            throw new InvalidSheetException("The claim was already reminded on " + today + ".");
        }
        SheetStore.ClaimFacts facts = store.claimFacts(id, cid);
        audit.record(AuditLines.claimLine(store.claimNumber(id, cid), "REMIND", id, user,
                "person=" + facts.person(), "amount=" + facts.amount(), "date=" + facts.date()));
        Integer gap = store.escalateAfter(id);
        if (gap != null && previous != null && !previous.plusDays(gap).isAfter(today) && store.escalateClaim(id, cid)) {
            audit.record(AuditLines.claimLine(store.claimNumber(id, cid), "ESCALATE", id, user,
                    "person=" + facts.person(), "amount=" + facts.amount(), "date=" + facts.date()));
        }
        sheet.set(SheetResponse.of(id, store));
    }
}
