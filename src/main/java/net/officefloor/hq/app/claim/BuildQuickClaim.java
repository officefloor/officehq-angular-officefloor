package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.util.Optional;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Quick-add as one change: every claim rule is checked before anything is written, so a refused
 * claim leaves no new person behind and writes nothing to the audit file. Then the person is added
 * (grade A) when the name is not on the sheet, and the DRAFT claim dated the entry date while set, else the sheet's today.
 */
public class BuildQuickClaim {
    public void build(@Val QuickClaimChange change, PersonRepository people, net.officefloor.hq.app.person.NameTree tree, SheetRepository sheets,
            ClaimRepository claims, PeriodRepository periods, SettingsRepository settings, RateRepository rates, Audit audit, Rollup rollup, Out<QuickClaim> out)
            throws InvalidClaimException {
        ClaimChange c = change.claim();
        String sheetId = c.sheetId();
        LocalDate date = settings.newClaimDate(sheetId, sheets.find(sheetId).orElseThrow().today());
        periods.lockSheet(sheetId); // holds the sheet's row: one quick-add at a time
        Optional<Person> found = people.findByNameOrAlias(sheetId, change.name());
        if (found.isEmpty() && tree.taken(sheetId, change.name())) {
            throw new InvalidClaimException("The name " + change.name() + " is already used on a sheet of this sheet's tree");
        }
        // The due-by the claim would be fixed with decides its period (a new person is grade A, without terms of their own).
        ClosedPeriods.refuse(periods, sheetId, found.isPresent()
                ? settings.dueBy(sheetId, found.get().gradeOn(date), found.get().termsOn(date), date)
                : settings.dueBy(sheetId, "A", null, date));
        if (found.isPresent()) {
            Retirement.refuse(found.get(), date);
        }
        Person person;
        if (found.isPresent()) {
            person = found.get();
        } else {
            Rollup.Snapshot before = rollup.snapshot(sheetId);
            person = people.insert(sheetId, change.name(), "A", null);
            audit.record("PERSON_ADDED sheet=" + sheetId + " by=" + c.user()
                    + " name=" + person.name() + " grade=" + person.grade());
            rollup.record(sheetId, c.user(), before);
        }
        Rollup.Snapshot before = rollup.snapshot(sheetId);
        Claim claim = claims.insert(sheetId, person.id(), c.amount(), date, c.note(),
                settings.dueBy(sheetId, person.gradeOn(date), person.termsOn(date), date));
        ClaimLog.write(sheetId, claim.id(), c.user(), claims, people, rates, settings, sheets);
        claim = claims.find(sheetId, claim.id()).orElseThrow();
        claim = LateEntries.mark(sheetId, claim, periods, claims);
        audit.record(ClaimAudit.line("CLAIM_ADDED", c.user(), person, claim));
        LateEntries.audit(claim, c.user(), person, audit);
        rollup.record(sheetId, c.user(), before);
        out.set(new QuickClaim(person, found.isEmpty(), claim));
    }
}
