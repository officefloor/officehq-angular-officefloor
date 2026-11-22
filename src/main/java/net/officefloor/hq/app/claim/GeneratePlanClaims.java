package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.plan.InvalidPlanException;
import net.officefloor.hq.app.plan.Plan;
import net.officefloor.hq.app.plan.PlanGenerate;
import net.officefloor.hq.app.plan.PlanRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * For every plan on the sheet, in the order added, a DRAFT claim of the plan's amount for every plan date (the start, then
 * every N days, or monthly on its day of the month) up to the plan's end and the sheet's today that has none yet, dated that day with an empty note — added as
 * the claim form adds it. A date the claim form refuses (retirement, a closed period) is skipped and tried again next time.
 */
public class GeneratePlanClaims {
    public void generate(@Val PlanGenerate change, PlanRepository plans, PersonRepository people, SheetRepository sheets,
            ClaimRepository claims, PeriodRepository periods, SettingsRepository settings, RateRepository rates, Audit audit,
            Rollup rollup, Out<PlanClaims> out) throws InvalidPlanException {
        String sheetId = change.sheetId();
        periods.lockSheet(sheetId);
        LocalDate today = sheets.find(sheetId).orElseThrow().today();
        List<Claim> made = new ArrayList<>();
        for (Plan plan : plans.list(sheetId)) {
            LocalDate last = plan.end().isBefore(today) ? plan.end() : today;
            for (LocalDate date : plan.datesUpTo(last)) {
                if (plans.made(plan.id(), date)) {
                    continue;
                }
                Optional<Person> found = people.find(sheetId, plan.personId());
                if (found.isEmpty()) {
                    break;
                }
                Person person = found.get();
                LocalDate dueBy;
                try {
                    Retirement.refuse(person, date);
                    dueBy = settings.dueBy(sheetId, person.gradeOn(date), person.termsOn(date), date);
                    ClosedPeriods.refuse(periods, sheetId, dueBy);
                } catch (InvalidClaimException refused) {
                    continue;
                }
                if (change.refusal() != null) {
                    // Nothing has been written yet: the first claim to make is where a user who may not change the sheet is refused.
                    throw new InvalidPlanException(change.refusal());
                }
                Rollup.Snapshot before = rollup.snapshot(sheetId);
                Claim claim = claims.insert(sheetId, person.id(), plan.amount(), date, "", null, dueBy, null, null);
                plans.record(sheetId, plan.id(), date, claim.id());
                ClaimLog.write(sheetId, claim.id(), change.user(), claims, people, rates, settings, sheets);
                claim = claims.find(sheetId, claim.id()).orElseThrow();
                claim = LateEntries.mark(sheetId, claim, periods, claims);
                audit.record(ClaimAudit.added(change.user(), person, claim));
                LateEntries.audit(claim, change.user(), person, audit);
                rollup.record(sheetId, change.user(), before);
                made.add(claim);
            }
        }
        out.set(new PlanClaims(List.copyOf(made)));
    }
}
