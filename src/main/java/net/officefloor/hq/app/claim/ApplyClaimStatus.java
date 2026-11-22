package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.util.Locale;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Move the claim to its next status when the stored status allows it; otherwise refuse and change nothing. */
public class ApplyClaimStatus {
    public void apply(@PathVariable("claimId") String claimId, @Val ClaimStatusChange change,
            ClaimRepository claims, PersonRepository people, RateRepository rates, PeriodRepository periods, Audit audit, Rollup rollup, Out<Claim> claimOut)
            throws ClaimNotFoundException, InvalidClaimException {
        long id;
        try {
            id = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(claimId);
        }
        Rollup.Snapshot figures = rollup.snapshot(change.sheetId());
        Claim before = claims.find(change.sheetId(), id).orElseThrow(() -> new ClaimNotFoundException(claimId));
        ClosedPeriods.refuse(periods, change.sheetId(), before.date());
        ClaimStatus.Action action = change.action();
        if (action == ClaimStatus.Action.SETTLE && before.status() == ClaimStatus.OPEN
                && change.user().equals(before.openedBy())) {
            throw new InvalidClaimException("The user who opened a claim cannot settle it");
        }
        if (!action.from().contains(before.status())
                || !claims.updateStatus(change.sheetId(), id, action.from(), action.to())) {
            throw new InvalidClaimException("A " + before.status() + " claim cannot be "
                    + action.name().toLowerCase(Locale.ROOT) + (action == ClaimStatus.Action.SETTLE ? "d" : "ed"));
        }
        if (action == ClaimStatus.Action.OPEN) {
            claims.assignNextNumber(change.sheetId(), id);
            claims.setOpenedBy(change.sheetId(), id, change.user());
        } else if (action == ClaimStatus.Action.VOID) {
            claims.clearNumber(change.sheetId(), id);
        } else if (action == ClaimStatus.Action.SETTLE) {
            // The due is fixed at settling (rounded half to even, like the live figure): amount times the rate in force for the person's grade on the claim's date (none when no rate applies), or its statement-bound figure.
            Person person = people.find(change.sheetId(), before.personId()).orElseThrow();
            // A claim bound by a statement is fixed at its bound figure.
            BigDecimal due = Dues.figure(before, rates.findOn(change.sheetId(), person.grade(), before.date()).orElse(null));
            claims.setSettledDue(change.sheetId(), id, due);
        }
        Claim claim = claims.find(change.sheetId(), id).orElseThrow();
        // A voided claim's audit line carries the number it had.
        Claim audited = action == ClaimStatus.Action.VOID
                ? new Claim(claim.id(), claim.sheetId(), claim.personId(), claim.amount(), claim.date(),
                        claim.note(), claim.status(), before.number(), claim.settledDue(), claim.openedBy(),
                        claim.stated(), claim.statedDue())
                : claim;
        String line = ClaimAudit.line(action.event(), change.user(),
                people.find(change.sheetId(), claim.personId()).orElseThrow(), audited);
        if (action == ClaimStatus.Action.SETTLE) {
            line += " due=" + (claim.settledDue() == null ? "n/a" : claim.settledDue().toPlainString());
        }
        audit.record(line);
        rollup.record(change.sheetId(), change.user(), figures);
        claimOut.set(claim);
    }
}
