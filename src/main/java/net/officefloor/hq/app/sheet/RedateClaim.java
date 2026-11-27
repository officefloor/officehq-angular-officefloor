package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Re-date an OPEN or PENDING claim; only a steward may. Its due-by stays as it was fixed and a figure bound by
 * a statement stays bound; its period follows the new date, and while period numbering is on a change of period
 * gives it the next number of its new period. A date after the person's retirement, a claim in a closed period
 * or a new date inside one is refused and nothing changes. Writes CLAIM_REDATED ending old= new=, then the
 * ROLLUP and TOTALS lines of any figures it moved.
 */
public class RedateClaim {

    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody RedateRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet)
            throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long cid = Claims.id(claimId, "No such claim on this sheet.");
        String text = request == null || request.date() == null ? "" : request.date().trim();
        if (text.isEmpty()) {
            throw new InvalidSheetException("A new date for the claim is required.");
        }
        LocalDate date;
        try {
            date = LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("The new date must be a date (yyyy-mm-dd).");
        }
        store.ensure(id);
        String by = user == null ? null : user.trim();
        if (!"steward".equals(store.role(id, by))) {
            throw new InvalidSheetException("Only a steward may re-date a claim.");
        }
        String status = store.claimStatus(id, cid);
        if (status == null) {
            throw new InvalidSheetException("No such claim on this sheet.");
        }
        if (!"OPEN".equals(status) && !"PENDING".equals(status)) {
            throw new InvalidSheetException("Only an OPEN or PENDING claim can be re-dated; this one is "
                    + status + ".");
        }
        LocalDate old = store.claimDate(id, cid);
        store.checkOpenPeriod(id, old);
        store.checkOpenPeriod(id, date);
        Long person = store.claimPersonId(id, cid);
        if (person != null) {
            store.checkNotRetired(id, person, date);
        }
        Rollup figures = Rollup.of(id, store);
        if (!store.redateClaim(id, cid, status, date)) {
            throw new InvalidSheetException("The claim changed meanwhile; reload the sheet.");
        }
        SheetStore.ClaimFacts facts = store.claimFacts(id, cid);
        audit.record(AuditLines.claimLine(store.claimNumber(id, cid), "CLAIM_REDATED", id, user,
                "person=" + facts.person(), "amount=" + facts.amount(), "date=" + facts.date())
                + " old=" + old + " new=" + date);
        sheet.set(Rollup.record(figures, id, user, store, audit));
    }
}
