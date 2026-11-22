package net.officefloor.hq.app.claim;

import java.time.LocalDate;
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
 * Re-date an OPEN or PENDING claim and write CLAIM_REDATED ... old=&lt;old date&gt; new=&lt;new date&gt;. Its due-by and
 * any statement binding stay as they are; so its period (by its due-by) and number stay too.
 * Refused, changing nothing: a date after the person's retirement, or a claim whose due-by is in a closed period.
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
        Claim before = claims.find(change.sheetId(), id).orElseThrow(() -> new ClaimNotFoundException(claimId));
        Claim claim = redate(change.sheetId(), change.user(), before, change.date(), claims, people, periods, audit, rollup);
        claimOut.set(claim);
    }

    /**
     * Re-date one claim by the row's rules (status, closed period, retirement), writing CLAIM_REDATED and the rollup
     * lines; refused with nothing written. Shared with the bulk re-date.
     */
    static Claim redate(String sheetId, String user, Claim before, LocalDate date, ClaimRepository claims,
            PersonRepository people, PeriodRepository periods, Audit audit, Rollup rollup) throws InvalidClaimException {
        long id = before.id();
        if (before.status() != ClaimStatus.OPEN && before.status() != ClaimStatus.PENDING) {
            throw new InvalidClaimException("A " + before.status() + " claim cannot be re-dated");
        }
        ClosedPeriods.refuse(periods, sheetId, before.periodDate());
        Person person = people.find(sheetId, before.personId()).orElseThrow();
        Retirement.refuse(person, date);
        Rollup.Snapshot figures = rollup.snapshot(sheetId);
        if (!claims.redate(sheetId, id, date)) {
            throw new InvalidClaimException("Only an OPEN or PENDING claim can be re-dated");
        }
        Claim claim = claims.find(sheetId, id).orElseThrow();
        audit.record(ClaimAudit.line("CLAIM_REDATED", user, person, claim)
                + " old=" + before.date() + " new=" + date);
        rollup.record(sheetId, user, figures);
        return claim;
    }
}
