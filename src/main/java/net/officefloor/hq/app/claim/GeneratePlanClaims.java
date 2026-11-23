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
 * the claim form adds it. A plan naming a descendant sheet makes its claims there instead, for the person of the same name
 * on it (none when there is none), by that sheet's rules and in that sheet's audit. A date the claim form refuses (retirement, a closed period) is skipped and tried again next time.
 */
public class GeneratePlanClaims {
    public void generate(@Val PlanGenerate change, PlanRepository plans, PersonRepository people, SheetRepository sheets,
            ClaimRepository claims, PeriodRepository periods, SettingsRepository settings, RateRepository rates, Audit audit,
            Rollup rollup, Out<PlanClaims> out) throws InvalidPlanException {
        String sheetId = change.sheetId();
        if (SettingsRepository.VIEWER_REFUSED.equals(change.refusal())) {
            // A viewer's generate makes nothing for them: it writes nothing and reports none made.
            out.set(new PlanClaims(List.of()));
            return;
        }
        periods.lockSheet(sheetId);
        LocalDate today = sheets.find(sheetId).orElseThrow().today();
        List<Claim> made = new ArrayList<>();
        java.util.Set<String> locked = new java.util.HashSet<>(List.of(sheetId));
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
                String on = sheetId;
                if (plan.targetSheet() != null) {
                    on = plan.targetSheet();
                    if (sheets.find(on).isEmpty()) {
                        break;
                    }
                    found = people.findByName(on, found.get().name());
                    if (found.isEmpty()) {
                        break;
                    }
                    if (!locked.contains(on)) {
                        periods.lockSheet(on);
                        locked.add(on);
                    }
                }
                Person person = found.get();
                LocalDate dueBy;
                try {
                    Retirement.refuse(person, date);
                    dueBy = settings.dueBy(on, person, date);
                    ClosedPeriods.refuse(periods, on, dueBy);
                } catch (InvalidClaimException refused) {
                    continue;
                }
                if (change.refusal() != null) {
                    // Nothing has been written yet: the first claim to make is where a user who may not change the sheet is refused.
                    throw new InvalidPlanException(change.refusal());
                }
                if (!on.equals(sheetId) && settings.isViewer(on, change.user())) {
                    throw new InvalidPlanException(SettingsRepository.VIEWER_REFUSED);
                }
                if (!on.equals(sheetId) && settings.isArchived(on)) {
                    throw new InvalidPlanException(SettingsRepository.ARCHIVED_REFUSED);
                }
                Rollup.Snapshot before = rollup.snapshot(on);
                Claim claim = claims.insert(on, person.id(), plan.amount(), date, "", null, dueBy, null, null);
                plans.record(sheetId, plan.id(), date, claim.id());
                ClaimLog.write(on, claim.id(), change.user(), claims, people, rates, settings, sheets);
                claim = claims.find(on, claim.id()).orElseThrow();
                claim = LateEntries.mark(on, claim, periods, claims);
                audit.record(ClaimAudit.added(change.user(), person, claim));
                LateEntries.audit(claim, change.user(), person, audit);
                rollup.record(on, change.user(), before);
                made.add(claim);
            }
        }
        out.set(new PlanClaims(List.copyOf(made)));
    }
}
