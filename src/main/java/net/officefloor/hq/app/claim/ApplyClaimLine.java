package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Add a line to a DRAFT claim, which counts as editing it: refused for a claim that is not a DRAFT, in a closed period or
 *  locked by another user's editor. The claim's amount becomes its lines' total, and
 *  CLAIM_LINE_ADDED ... label=<label> qty=<qty> unit=<unit> is written. */
public class ApplyClaimLine {
    public void apply(@PathVariable("claimId") String claimId, @Val ClaimLineChange change,
            ClaimRepository claims, PersonRepository people, PeriodRepository periods, Audit audit, Rollup rollup,
            Out<Claim> claimOut) throws ClaimNotFoundException, InvalidClaimException {
        long id;
        try {
            id = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(claimId);
        }
        String sheetId = change.sheetId();
        Claim current = claims.find(sheetId, id).orElseThrow(() -> new ClaimNotFoundException(claimId));
        if (current.status() != ClaimStatus.DRAFT) {
            throw new InvalidClaimException("Only a DRAFT claim can have lines added; this one is " + current.status());
        }
        if (current.lockedBy() != null && !current.lockedBy().equals(change.user())) {
            throw new InvalidClaimException("The claim is being edited by " + current.lockedBy());
        }
        ClosedPeriods.refuse(periods, sheetId, current.periodDate());
        BigDecimal total = claims.linesTotal(id).add(change.unit().multiply(BigDecimal.valueOf(change.qty()))).setScale(2);
        if (total.precision() - total.scale() > 12) {
            throw new InvalidClaimException("The claim's lines add up to more than a claim can hold");
        }
        Rollup.Snapshot before = rollup.snapshot(sheetId);
        claims.addLine(id, change.label(), change.qty(), change.unit());
        if (!claims.setDraftAmount(sheetId, id, total)) {
            throw new InvalidClaimException("Only a DRAFT claim can have lines added");
        }
        claims.setEditedBy(sheetId, id, change.user());
        Claim claim = claims.find(sheetId, id).orElseThrow();
        audit.record(ClaimAudit.line("CLAIM_LINE_ADDED", change.user(),
                people.find(sheetId, claim.personId()).orElseThrow(), claim)
                + " label=" + change.label() + " qty=" + change.qty() + " unit=" + change.unit().toPlainString());
        rollup.record(sheetId, change.user(), before);
        claimOut.set(claim);
    }
}
