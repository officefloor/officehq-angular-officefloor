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
 * a statement stays bound; its period (that of its due-by) and its number stay as they are. A date after the person's retirement or a
 * claim whose due-by is in a closed period is refused and nothing changes. Writes CLAIM_REDATED ending old= new=, then the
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
        LocalDate date = date(request);
        store.ensure(id);
        Rollup figures = Rollup.of(id, store);
        redate(id, cid, date, user, store, audit);
        sheet.set(Rollup.record(figures, id, user, store, audit));
    }

    /** The new date of a re-dating request; refused when blank or not a date. */
    static LocalDate date(RedateRequest request) throws InvalidSheetException {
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
        return date;
    }

    /**
     * Re-date one claim by the rules above, writing its CLAIM_REDATED line (not the rollup lines); refused with
     * nothing changed when the user or the claim may not be re-dated.
     */
    static void redate(String id, long cid, LocalDate date, String user, SheetStore store, Audit audit)
            throws InvalidSheetException {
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
        store.checkOpenPeriodOfClaim(id, cid);
        Long person = store.claimPersonId(id, cid);
        if (person != null) {
            store.checkNotRetired(id, person, date);
        }
        if (!store.redateClaim(id, cid, status, date)) {
            throw new InvalidSheetException("The claim changed meanwhile; reload the sheet.");
        }
        SheetStore.ClaimFacts facts = store.claimFacts(id, cid);
        audit.record(AuditLines.claimLine(store.claimNumber(id, cid), "CLAIM_REDATED", id, user,
                "person=" + facts.person(), "amount=" + facts.amount(), "date=" + facts.date())
                + " old=" + old + " new=" + date);
    }
}
