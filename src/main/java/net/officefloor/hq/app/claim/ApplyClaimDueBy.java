package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Set a DRAFT, OPEN or PENDING claim's due-by directly and write CLAIM_DUE_BY_SET ... old=&lt;old due-by&gt;
 * new=&lt;new due-by&gt;. A due-by set this way stays as set: a holiday added later does not move it. Its overdue, late
 * charge, grace and period follow the set date. Refused, changing nothing: any other status, or an old or new due-by
 * in a closed period.
 */
public class ApplyClaimDueBy {
    public void apply(@PathVariable("claimId") String claimId, @Val ClaimDueByChange change,
            ClaimRepository claims, PersonRepository people, PeriodRepository periods, Audit audit, Rollup rollup,
            Out<Claim> claimOut) throws ClaimNotFoundException, InvalidClaimException {
        long id;
        try {
            id = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(claimId);
        }
        String sheetId = change.sheetId();
        Claim before = claims.find(sheetId, id).orElseThrow(() -> new ClaimNotFoundException(claimId));
        ClaimStatus s = before.status();
        if (s != ClaimStatus.DRAFT && s != ClaimStatus.OPEN && s != ClaimStatus.PENDING) {
            throw new InvalidClaimException("A " + s + " claim's due-by cannot be set");
        }
        LocalDate dueBy = change.dueBy();
        ClosedPeriods.refuse(periods, sheetId, before.periodDate());
        ClosedPeriods.refuse(periods, sheetId, dueBy);
        Person person = people.find(sheetId, before.personId()).orElseThrow();
        Rollup.Snapshot figures = rollup.snapshot(sheetId);
        if (!claims.setDueBy(sheetId, id, dueBy)) {
            throw new InvalidClaimException("Only a DRAFT, OPEN or PENDING claim's due-by can be set");
        }
        Claim claim = claims.find(sheetId, id).orElseThrow();
        audit.record(ClaimAudit.line("CLAIM_DUE_BY_SET", change.user(), person, claim)
                + " old=" + (before.dueBy() == null ? "" : before.dueBy()) + " new=" + dueBy);
        rollup.record(sheetId, change.user(), figures);
        claimOut.set(claim);
    }
}
