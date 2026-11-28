package net.officefloor.hq.app.plan;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * For every plan on the sheet in the order added, make a DRAFT claim with the plan's amount for each plan
 * date (the start, then every N days, or the plan's day in every month from the start's month) up to the plan's end and the sheet's today that has none yet, dated
 * that day with an empty note, by the claim form's rules: a date the form refuses is skipped (and tried
 * again by the next generate); a date on or after a pause and before its resume is skipped for good. A viewer makes nothing: each date is refused to them as the claim form would, so 0 is made.
 */
public class GeneratePlans {
    public void generate(@PathVariable("sheetId") String sheetId, @RequestBody GeneratePlansRequest request,
            SheetRepository sheets, SettingRepository settings, PlanRepository plans, ClaimRepository claims,
            PeriodRepository periods, PersonRepository people, Audit audit, Rollup rollup,
            ObjectResponse<GeneratePlansResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        LocalDate today = sheets.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        plans.lockSheet(id);
        int made = 0;
        for (PlanResponse plan : plans.list(id)) {
            String personName = claims.personName(id, plan.personId());
            if (personName == null) continue;
            // A plan naming a descendant sheet makes its claims there, for the person of the same name, by that sheet's rules.
            String target = plan.sheet() == null ? id : plan.sheet();
            Long personId = target.equals(id) ? Long.valueOf(plan.personId()) : people.idNamed(target, personName);
            if (personId == null) continue;
            String claimName = target.equals(id) ? personName : claims.personName(target, personId);
            java.math.BigDecimal amount = new java.math.BigDecimal(plan.amount());
            LocalDate end = LocalDate.parse(plan.end());
            if (today.isBefore(end)) end = today;
            java.util.List<PlanRepository.Pause> pauses = plans.pauses(plan.id());
            for (LocalDate on : planDates(plan, end)) {
                if (PlanRepository.skipped(pauses, on)) continue;
                if (plans.made(plan.id(), on)) continue;
                LocalDate dueBy = claims.dueByFor(target, personId, on);
                try {
                    periods.requireOpen(target, dueBy);
                    people.requireNotRetiredOn(target, personId, on);
                    // the claim form refuses a viewer, so a viewer's generate makes nothing and reports 0
                    settings.refuseViewer(id, by);
                    if (!target.equals(id)) settings.refuseViewer(target, by);
                } catch (InvalidSheetException refused) {
                    continue;
                }
                Rollup.Snapshot figuresBefore = rollup.snapshot(target);
                long claimId = claims.add(target, personId, amount, on, "", null, null);
                audit.record("CLAIM_ADDED sheet=" + target + " by=" + by + " person=" + claimName + " amount="
                        + amount.toPlainString() + " date=" + on);
                if (periods.softClosedOn(target, dueBy)) {
                    claims.markLateEntry(target, claimId);
                    audit.record("LATE_ENTRY sheet=" + target + " by=" + by + " person=" + claimName + " amount="
                            + amount.toPlainString() + " date=" + on);
                }
                rollup.report(target, by, figuresBefore);
                claims.log(target, claimId, "DRAFT", by, today, rollup.dueText(target, claimId));
                plans.recordMade(id, plan.id(), on, claimId);
                made++;
            }
        }
        response.send(new GeneratePlansResponse(made));
    }

    /** The plan's dates up to the end: every N days from the start, or its day in every month from the start's month (clamped to the month's last day, dates before the start left out). */
    static java.util.List<LocalDate> planDates(PlanResponse plan, LocalDate end) {
        java.util.List<LocalDate> dates = new java.util.ArrayList<>();
        LocalDate start = LocalDate.parse(plan.start());
        if (plan.day() == null) {
            for (LocalDate on = start; !on.isAfter(end); on = on.plusDays(plan.every())) dates.add(on);
            return dates;
        }
        for (java.time.YearMonth month = java.time.YearMonth.from(start); !month.atDay(1).isAfter(end); month = month.plusMonths(1)) {
            LocalDate on = month.atDay(Math.min(plan.day(), month.lengthOfMonth()));
            if (on.isBefore(start) || on.isAfter(end)) continue;
            dates.add(on);
        }
        return dates;
    }
}
