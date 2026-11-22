package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonNotFoundException;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Add the claim to the person; a claim without a date takes the entry date while set, else the sheet's today. */
public class BuildClaim {
    public void build(@PathVariable("personId") String personId, @Val ClaimChange change,
            PersonRepository people, SheetRepository sheets, ClaimRepository claims, PeriodRepository periods, SettingsRepository settings, RateRepository rates, Audit audit, Rollup rollup, Out<Claim> claimOut)
            throws PersonNotFoundException, InvalidClaimException {
        long id;
        try {
            id = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(personId);
        }
        Person person = people.find(change.sheetId(), id)
                .orElseThrow(() -> new PersonNotFoundException(personId));
        LocalDate date = change.date() != null ? change.date()
                : settings.newClaimDate(change.sheetId(), sheets.find(change.sheetId()).orElseThrow().today());
        Corrections.refuse(claims, change.sheetId(), id, change);
        Retirement.refuse(person, date);
        LocalDate dueBy = settings.dueBy(change.sheetId(), person.gradeOn(date), person.termsOn(date), date);
        ClosedPeriods.refuse(periods, change.sheetId(), dueBy);
        ClaimRules.refuseUsedRef(claims, change.sheetId(), change.ref(), null);
        Rollup.Snapshot before = rollup.snapshot(change.sheetId());
        Claim claim = claims.insert(change.sheetId(), id, change.amount(), date, change.note(), change.corrects(), dueBy, change.ref(), change.tags());
        ClaimLog.write(change.sheetId(), claim.id(), change.user(), claims, people, rates, settings, sheets);
        claim = claims.find(change.sheetId(), claim.id()).orElseThrow();
        claim = LateEntries.mark(change.sheetId(), claim, periods, claims);
        audit.record(ClaimAudit.added(change.user(), person, claim));
        LateEntries.audit(claim, change.user(), person, audit);
        rollup.record(change.sheetId(), change.user(), before);
        claimOut.set(claim);
    }
}
