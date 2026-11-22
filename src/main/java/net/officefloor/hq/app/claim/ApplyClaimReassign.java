package net.officefloor.hq.app.claim;

import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * A steward moves a DRAFT, OPEN or PENDING claim to another person on the sheet. The claim keeps its
 * date, takes the next number in the sequence it would be numbered in (a draft, having none, gets none), is released from any statement binding (live until its new person's next
 * statement) and is listed as its new person's newest claim. Anything else is refused before writing.
 */
public class ApplyClaimReassign {
    private static final Set<ClaimStatus> MOVABLE = Set.of(ClaimStatus.DRAFT, ClaimStatus.OPEN, ClaimStatus.PENDING);

    public void apply(@PathVariable("claimId") String claimId, @Val ClaimReassignChange change,
            ClaimRepository claims, PersonRepository people, PeriodRepository periods, SettingsRepository settings, SheetRepository sheets,
            Audit audit, Rollup rollup, Out<Claim> claimOut) throws ClaimNotFoundException, InvalidClaimException {
        long id;
        try {
            id = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(claimId);
        }
        String sheetId = change.sheetId();
        Rollup.Snapshot figures = rollup.snapshot(sheetId);
        Claim before = claims.find(sheetId, id).orElseThrow(() -> new ClaimNotFoundException(claimId));
        if (!settings.permits(sheetId, "reassign", change.user())) {
            throw new InvalidClaimException("Your role may not move a claim to another person on this sheet");
        }
        if (!MOVABLE.contains(before.status())) {
            throw new InvalidClaimException("A " + before.status() + " claim cannot be moved to another person");
        }
        Person from = people.find(sheetId, before.personId()).orElseThrow();
        Person to = people.find(sheetId, change.personId())
                .orElseThrow(() -> new InvalidClaimException("Choose a person on this sheet to move the claim to"));
        if (to.id() == from.id()) {
            throw new InvalidClaimException("The claim is already " + from.name() + "'s");
        }
        Retirement.refuse(to, before.date()); // as a bulk move: not onto a person retired before the claim's date
        ClosedPeriods.refuse(periods, sheetId, before.periodDate());
        if (!claims.reassign(sheetId, id, to.id())) {
            throw new InvalidClaimException("The claim cannot be moved to another person");
        }
        if (before.number() != null) {
            ClaimTransition.assignNumber(sheetId, id, before.periodDate(), claims, periods, settings, sheets);
        }
        Claim claim = claims.find(sheetId, id).orElseThrow();
        audit.record(ClaimAudit.line("CLAIM_REASSIGNED", change.user(), to, claim)
                + " from=" + from.name() + " to=" + to.name());
        rollup.record(sheetId, change.user(), figures);
        claimOut.set(claim);
    }
}
