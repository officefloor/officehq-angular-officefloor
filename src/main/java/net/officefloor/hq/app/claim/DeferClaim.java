package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Defer an OPEN claim until a date after the sheet's today: until the sheet's today reaches it the
 * claim counts in no total, is not overdue, cannot be settled and is left unbound by a statement. A
 * claim that is not OPEN, a date not after today, or a claim in a closed period is refused, writing nothing.
 */
public class DeferClaim {
    public void defer(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimDeferRequest request, ClaimRepository claims, PeriodRepository periods, Audit audit,
            Rollup rollup, net.officefloor.hq.app.setting.SettingRepository settings, ObjectResponse<ClaimResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        long cid;
        try {
            cid = Long.parseLong(claimId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such claim.");
        }
        ClaimResponse claim = claims.find(id, cid);
        if (claim == null) throw new InvalidSheetException("No such claim.");
        periods.requireOpen(id, ClaimRepository.dueByOf(claim));
        if (!claim.status().equals("OPEN"))
            throw new InvalidSheetException("A " + claim.status() + " claim cannot be deferred.");
        String raw = request == null || request.until() == null ? "" : request.until().trim();
        LocalDate until;
        try {
            until = LocalDate.parse(raw);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("Enter the date to defer the claim until as yyyy-mm-dd.");
        }
        LocalDate today = claims.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        if (!until.isAfter(today))
            throw new InvalidSheetException("Defer the claim to a date after the sheet's today (" + today + ").");
        String personName = claims.personName(id, claim.personId());
        if (personName == null) throw new InvalidSheetException("No such person.");
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        if (!claims.defer(id, cid, until))
            throw new InvalidSheetException("The claim was changed by someone else; reload the sheet.");
        audit.record("CLAIM_DEFERRED sheet=" + id + " by=" + by + " person=" + personName
                + " amount=" + claim.amount() + " date=" + claim.date()
                + (claim.number() == null ? "" : " number=" + claim.number())
                + " until=" + until);
        rollup.report(id, by, figuresBefore);
        response.send(claims.find(id, cid));
    }
}
