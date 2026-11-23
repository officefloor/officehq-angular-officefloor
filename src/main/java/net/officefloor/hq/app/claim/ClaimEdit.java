package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rollup.Rollup;

/** A draft claim's edit as the claim form makes it: refused unless DRAFT, while another user's editor locks it, when its
 *  lines total another amount, or by the corrections, retirement, closed-period and reference rules; else it is changed,
 *  marked edited by the user, the user's lock released, and CLAIM_EDITED written. */
public final class ClaimEdit {
    private ClaimEdit() {
    }

    /** Edit the claim {@code id} on the change's sheet as {@code change} says, its date {@code date}; the edited claim. */
    public static Claim edit(long id, ClaimChange change, LocalDate date, ClaimRepository claims, PersonRepository people,
            PeriodRepository periods, Audit audit, Rollup rollup) throws ClaimNotFoundException, InvalidClaimException {
        Claim current = claims.find(change.sheetId(), id).orElseThrow(() -> new ClaimNotFoundException(String.valueOf(id)));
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
        return claim;
    }
}
