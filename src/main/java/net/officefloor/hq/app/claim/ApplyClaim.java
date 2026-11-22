package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Change a draft claim's amount, date, note, reference and tags; a blank date takes the sheet's today. Refused while another
 *  user's editor locks the claim; a save releases the saver's lock. */
public class ApplyClaim {
    public void apply(@PathVariable("claimId") String claimId, @Val ClaimChange change,
            SheetRepository sheets, ClaimRepository claims, PersonRepository people, PeriodRepository periods, Audit audit, Rollup rollup,
            Out<Claim> claimOut) throws ClaimNotFoundException, InvalidClaimException {
        long id;
        try {
            id = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(claimId);
        }
        LocalDate date = change.date() != null ? change.date()
                : sheets.find(change.sheetId()).orElseThrow().today();
        Claim current = claims.find(change.sheetId(), id).orElseThrow(() -> new ClaimNotFoundException(claimId));
        if (current.status() != ClaimStatus.DRAFT) {
            throw new InvalidClaimException("A " + current.status() + " claim cannot be edited; void it and add a new one");
        }
        if (current.lockedBy() != null && !current.lockedBy().equals(change.user())) {
            throw new InvalidClaimException("The claim is being edited by " + current.lockedBy());
        }
        if (claims.hasLines(id) && claims.linesTotal(id).compareTo(change.amount()) != 0) {
            throw new InvalidClaimException("The claim's amount is the total of its lines, " + claims.linesTotal(id).toPlainString()
                    + "; add a line to change it");
        }
        Corrections.refuse(claims, change.sheetId(), current.personId(), change, id);
        Retirement.refuse(people.find(change.sheetId(), current.personId()).orElseThrow(), date);
        // The claim's period follows its due-by, which an edit leaves as it is.
        ClosedPeriods.refuse(periods, change.sheetId(), current.periodDate());
        ClaimRules.refuseUsedRef(claims, change.sheetId(), change.ref(), id);
        Rollup.Snapshot before = rollup.snapshot(change.sheetId());
        if (!claims.update(change.sheetId(), id, change.amount(), date, change.note(), change.corrects(), change.ref(), change.tags())) {
            throw new InvalidClaimException("Only a DRAFT claim can be edited; void it and add a new one");
        }
        claims.setEditedBy(change.sheetId(), id, change.user());
        claims.unlock(change.sheetId(), id, change.user());
        Claim claim = claims.find(change.sheetId(), id).orElseThrow();
        audit.record(ClaimAudit.line("CLAIM_EDITED", change.user(),
                people.find(change.sheetId(), claim.personId()).orElseThrow(), claim));
        rollup.record(change.sheetId(), change.user(), before);
        claimOut.set(claim);
    }
}
