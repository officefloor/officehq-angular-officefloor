package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.WatchRepository;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.Role;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * A steward re-settles a SETTLED claim (not in a closed period): its settled due is fixed again at the figure it
 * would have today as an open claim bound by no statement — today's rates, grades, floor and late charge.
 * Logs a SETTLED line and writes CLAIM_RESETTLED ... old=&lt;previous&gt; new=&lt;new&gt;. Anything else is refused, changing nothing.
 */
public class ApplyClaimResettle {
    public void apply(@PathVariable("claimId") String claimId, @Val ClaimResettleChange change,
            ClaimRepository claims, PersonRepository people, RateRepository rates, PeriodRepository periods,
            SettingsRepository settings, SheetRepository sheets, Audit audit, Rollup rollup, WatchRepository watches, Out<Claim> claimOut)
            throws ClaimNotFoundException, InvalidClaimException {
        long id;
        try {
            id = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(claimId);
        }
        String sheetId = change.sheetId();
        Claim before = claims.find(sheetId, id).orElseThrow(() -> new ClaimNotFoundException(claimId));
        if (settings.roleOf(sheetId, change.user()) != Role.STEWARD) {
            throw new InvalidClaimException("Only a steward can re-settle a claim");
        }
        ClosedPeriods.refuse(periods, sheetId, before.periodDate());
        if (before.status() != ClaimStatus.SETTLED) {
            throw new InvalidClaimException("A " + before.status() + " claim cannot be re-settled");
        }
        Rollup.Snapshot figures = rollup.snapshot(sheetId);
        Dues.Late late = settings.late(sheetId, sheets.find(sheetId).orElseThrow().today());
        // The claim as if open today and bound by no statement.
        Claim asOpen = new Claim(before.id(), before.sheetId(), before.personId(), before.amount(), before.date(),
                before.note(), ClaimStatus.OPEN, before.number(), null, before.openedBy(), false, null,
                before.corrects(), before.roundDate(), before.listed(), before.dueBy(), before.log(), null, false, before.proofs(),
                before.splitFrom(), before.lockedBy(), before.lateEntry(), before.remindedOn(), before.ref(), before.tags(),
                before.voidReason(), before.comments(), before.settleBatch(), before.lines(), before.waived(), before.photoProofs(), before.held(), before.shares());
        Person person = people.find(sheetId, before.personId()).orElseThrow();
        BigDecimal due = Dues.due(asOpen, rates.findOn(sheetId, person.gradeOn(before.date()), before.date(), before.id()).orElse(null),
                settings.floor(sheetId), late);
        if (!claims.resettle(sheetId, id, due)) {
            throw new InvalidClaimException("Only a SETTLED claim can be re-settled");
        }
        ClaimLog.write(sheetId, id, change.user(), claims, people, rates, settings, sheets);
        Claim claim = claims.find(sheetId, id).orElseThrow();
        audit.record(ClaimAudit.line("CLAIM_RESETTLED", change.user(), person, claim)
                + " old=" + format(before.settledDue()) + " new=" + format(claim.settledDue()));
        Notify.watchers(change.user(), person, claim, watches, audit);
        rollup.record(sheetId, change.user(), figures);
        claimOut.set(claim);
    }

    private static String format(BigDecimal v) {
        return v == null ? "n/a" : v.setScale(2).toPlainString();
    }
}
