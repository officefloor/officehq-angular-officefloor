package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Defer an OPEN claim until a date after the sheet's today: until the sheet's today reaches it the claim counts
 * in no total, is not overdue, cannot be settled and is left unbound by a statement. A claim a statement binds
 * stays in the totals, counts and can be settled while bound: its deferral takes effect only once the binding
 * ends (the statement is cancelled, or the next statement leaves it unbound). A claim that is not OPEN,
 * a date not after today or a claim dated in a closed period is refused and nothing changes. Writes
 * CLAIM_DEFERRED ending until=, then the ROLLUP and TOTALS lines of the figures it moved.
 */
public class DeferClaim {

    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody DeferRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet)
            throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long cid = Claims.id(claimId, "No such claim on this sheet.");
        String text = request == null || request.until() == null ? "" : request.until().trim();
        if (text.isEmpty()) {
            throw new InvalidSheetException("A date to defer the claim until is required.");
        }
        LocalDate until;
        try {
            until = LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("The date to defer until must be a date (yyyy-mm-dd).");
        }
        store.ensure(id);
        String status = store.claimStatus(id, cid);
        if (status == null) {
            throw new InvalidSheetException("No such claim on this sheet.");
        }
        store.checkOpenPeriodOfClaim(id, cid);
        if (!"OPEN".equals(status)) {
            throw new InvalidSheetException("Only an OPEN claim can be deferred; this one is " + status + ".");
        }
        if (!until.isAfter(store.today(id))) {
            throw new InvalidSheetException("A claim can only be deferred to a date after the sheet's today.");
        }
        Rollup figures = Rollup.of(id, store);
        if (!store.deferClaim(id, cid, until)) {
            throw new InvalidSheetException("The claim changed meanwhile; reload the sheet.");
        }
        SheetStore.ClaimFacts facts = store.claimFacts(id, cid);
        audit.record(AuditLines.claimLine(store.claimNumber(id, cid), "CLAIM_DEFERRED", id, user,
                "person=" + facts.person(), "amount=" + facts.amount(), "date=" + facts.date())
                + " until=" + until);
        sheet.set(Rollup.record(figures, id, user, store, audit));
    }
}
