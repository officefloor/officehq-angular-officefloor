package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Defers an OPEN claim of the sheet until a date after the sheet's today, writes CLAIM_DEFERRED (ending
 * {@code until=<date>}) and the moved figures, and publishes the sheet. Refused when the claim is not OPEN, the date is
 * not after today or the claim lies in a closed period.
 */
public class ApplyDefer {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ValidDefer defer, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, ClaimNotFoundException, InvalidClaimStatusException, ClosedPeriodException {
        String id = SheetIds.valid(sheetId);
        long cid = Ids.parse(claimId);
        ClaimStatus current = cid < 0 ? null : repository.claimStatus(id, cid);
        if (current == null) {
            throw new ClaimNotFoundException("No such claim on this sheet");
        }
        repository.lockSheet(id);
        StoredClaim claim = repository.claim(id, cid);
        repository.checkOpenPeriod(id, claim.dueBy());
        LocalDate today = repository.today(id);
        if (!defer.until().isAfter(today)) {
            throw new InvalidClaimStatusException("A claim can only be deferred to a date after " + today, true);
        }
        Sheet before = repository.find(id);
        if (!repository.deferClaim(id, cid, defer.until())) {
            throw new InvalidClaimStatusException("A " + current + " claim cannot be deferred", true);
        }
        audit.claimEvent(id, user, "CLAIM_DEFERRED", claim.person(), claim.amount(), claim.date(), claim.number(),
                " until=" + defer.until());
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
