package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.util.Objects;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.Period;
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
 * Re-date an OPEN or PENDING claim and write CLAIM_REDATED ... old=&lt;old date&gt; new=&lt;new date&gt;. Its due-by and
 * any statement binding stay as they are; its period follows the new date, and when per-period numbering is in force
 * and the period changes, it takes the next number of its new period's sequence (the old one is never reused).
 * Refused, changing nothing: a date after the person's retirement, a claim in a closed period or a new date inside one.
 */
public class ApplyClaimRedate {
    public void apply(@PathVariable("claimId") String claimId, @Val ClaimRedateChange change,
            ClaimRepository claims, PersonRepository people, PeriodRepository periods, SettingsRepository settings,
            SheetRepository sheets, Audit audit, Rollup rollup, Out<Claim> claimOut)
            throws ClaimNotFoundException, InvalidClaimException {
        long id;
        try {
            id = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(claimId);
        }
        String sheetId = change.sheetId();
        Claim before = claims.find(sheetId, id).orElseThrow(() -> new ClaimNotFoundException(claimId));
        if (before.status() != ClaimStatus.OPEN && before.status() != ClaimStatus.PENDING) {
            throw new InvalidClaimException("A " + before.status() + " claim cannot be re-dated");
        }
        ClosedPeriods.refuse(periods, sheetId, before.date());
        LocalDate date = change.date();
        var closed = periods.closedOn(sheetId, date);
        if (closed.isPresent()) {
            throw new InvalidClaimException("The new date " + date + " is in the closed period " + closed.get().name());
        }
        Person person = people.find(sheetId, before.personId()).orElseThrow();
        Retirement.refuse(person, date);
        Rollup.Snapshot figures = rollup.snapshot(sheetId);
        if (!claims.redate(sheetId, id, date)) {
            throw new InvalidClaimException("Only an OPEN or PENDING claim can be re-dated");
        }
        String oldPeriod = periods.on(sheetId, before.date()).map(Period::name).orElse(null);
        String newPeriod = periods.on(sheetId, date).map(Period::name).orElse(null);
        if (!Objects.equals(oldPeriod, newPeriod) && perPeriodNumbering(sheetId, settings, sheets)) {
            claims.assignNextPeriodNumber(sheetId, id, newPeriod);
        }
        Claim claim = claims.find(sheetId, id).orElseThrow();
        audit.record(ClaimAudit.line("CLAIM_REDATED", change.user(), person, claim)
                + " old=" + before.date() + " new=" + date);
        rollup.record(sheetId, change.user(), figures);
        claimOut.set(claim);
    }

    /** Whether claims are numbered per period now: the same rule as when a claim is opened. */
    private static boolean perPeriodNumbering(String sheetId, SettingsRepository settings, SheetRepository sheets) {
        LocalDate today = sheets.find(sheetId).orElseThrow().today();
        LocalDate from = settings.periodNumberingFrom(sheetId).orElse(null);
        return from != null && !today.isBefore(from);
    }
}
