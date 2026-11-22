package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Defer an OPEN claim (not in a closed period) to a date after the sheet's today and write
 * CLAIM_DEFERRED ... until=&lt;date&gt;. Anything else is refused, changing nothing.
 */
public class ApplyClaimDefer {
    public void apply(@PathVariable("claimId") String claimId, @Val ClaimDeferChange change,
            ClaimRepository claims, PersonRepository people, PeriodRepository periods, SheetRepository sheets,
            Audit audit, Rollup rollup, Out<Claim> claimOut) throws ClaimNotFoundException, InvalidClaimException {
        long id;
        try {
            id = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(claimId);
        }
        String sheetId = change.sheetId();
        Claim before = claims.find(sheetId, id).orElseThrow(() -> new ClaimNotFoundException(claimId));
        ClosedPeriods.refuse(periods, sheetId, before.periodDate());
        if (before.status() != ClaimStatus.OPEN) {
            throw new InvalidClaimException("A " + before.status() + " claim cannot be deferred");
        }
        LocalDate today = sheets.find(sheetId).orElseThrow().today();
        if (!change.until().isAfter(today)) {
            throw new InvalidClaimException("A claim can be deferred only to a date after today (" + today + ")");
        }
        Rollup.Snapshot figures = rollup.snapshot(sheetId);
        if (!claims.defer(sheetId, id, change.until())) {
            throw new InvalidClaimException("Only an OPEN claim can be deferred");
        }
        Claim claim = claims.find(sheetId, id).orElseThrow();
        audit.record(ClaimAudit.line("CLAIM_DEFERRED", change.user(),
                people.find(sheetId, claim.personId()).orElseThrow(), claim) + " until=" + change.until());
        rollup.record(sheetId, change.user(), figures);
        claimOut.set(claim);
    }
}
