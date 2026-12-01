package net.officefloor.hq.app.plan;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRefs;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.claim.ClosedPeriods;
import net.officefloor.hq.app.claim.InvalidClaimException;
import net.officefloor.hq.app.claim.LateEntries;
import net.officefloor.hq.app.claim.Retirement;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * For every plan on the sheet, in the order added, a DRAFT claim of the plan's amount with an empty note for each plan
 * date (the start, then every N days; or the day of the month in every month from the start's) up to the end and the sheet's today that has none yet and that no pause skips (on or after the day paused and before the day resumed). A date the claim form
 * refuses (a closed period, a retirement) is skipped, to be tried again next time. A viewer's generate makes nothing (none made). Each claim is audited as CLAIM_ADDED.
 */
public class GeneratePlanClaims {
    public void generate(@PathVariable("sheetId") String sheetId, @Val PlanGenerateRequest request,
            SheetRepository sheets, PersonRepository people, ClaimRepository claims, PeriodRepository periods,
            PlanRepository plans, Audit audit, Rollup rollup, SettingsRepository settings, Out<PlansGenerated> out)
            throws SheetNotFoundException, ViewerRefusedException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        List<ClaimResponse> made = new ArrayList<>();
        if (SettingsRepository.VIEWER.equals(settings.roleOf(id, request.user()))) {
            // a viewer makes nothing: the generate goes through with none made, writing nothing
            out.set(new PlansGenerated(0, List.of(), plans.list(id)));
            return;
        }
        for (PlanResponse plan : plans.list(id)) {
            String name = people.name(id, plan.personId()).orElse(null);
            if (name == null) {
                continue;
            }
            LocalDate end = LocalDate.parse(plan.end());
            LocalDate last = end.isBefore(today) ? end : today;
            java.util.Set<LocalDate> done = plans.datesMade(plan.id());
            List<PlanPause> pauses = plans.pauses(plan.id());
            for (LocalDate date : planDates(plan, last)) {
                if (done.contains(date) || PlanPause.skipped(pauses, date)) {
                    continue;
                }
                try {
                    ClosedPeriods.refuse(periods, id, claims.dueByFor(id, plan.personId(), date));
                    Retirement.refuse(people, id, plan.personId(), date);
                } catch (InvalidClaimException e) {
                    continue;
                }
                // a change: refused, before anything is written, for a viewer or on an archived sheet
                Viewers.refuse(settings, id, request.user());
                Rollup.Snapshot before = rollup.take(id);
                ClaimResponse claim = claims.add(id, plan.personId(), new java.math.BigDecimal(plan.amount()), date, "",
                        null, null);
                plans.recordMade(plan.id(), date, claim.id());
                audit.change("CLAIM_ADDED", id, request.user(), ClaimRefs.addedFields(name, claim));
                LateEntries.record(periods, claims, audit, id, request.user(), name, claim);
                claims.log(id, claim.id(), request.user());
                rollup.record(id, request.user(), before);
                made.add(claims.find(id, claim.id()).orElse(claim));
            }
        }
        out.set(new PlansGenerated(made.size(), List.copyOf(made), plans.list(id)));
    }

    /**
     * The first (at most) count plan dates after today and on or before the plan's end, as yyyy-mm-dd, leaving out
     * the dates a pause skips (a plan still paused has none).
     */
    static List<String> nextDates(PlanResponse plan, List<PlanPause> pauses, LocalDate today, int count) {
        List<String> next = new ArrayList<>();
        for (LocalDate date : planDates(plan, LocalDate.parse(plan.end()))) {
            if (date.isAfter(today) && !PlanPause.skipped(pauses, date)) {
                next.add(date.toString());
                if (next.size() == count) {
                    break;
                }
            }
        }
        return next;
    }

    /**
     * The plan's dates up to the last: the start then every N days, or for a monthly plan its day in every month from
     * the start's month (a day beyond the month's length on its last day), dates before the start left out.
     */
    static List<LocalDate> planDates(PlanResponse plan, LocalDate last) {
        LocalDate start = LocalDate.parse(plan.start());
        List<LocalDate> dates = new ArrayList<>();
        if (plan.day() != null) {
            for (java.time.YearMonth month = java.time.YearMonth.from(start); !month.atDay(1).isAfter(last);
                    month = month.plusMonths(1)) {
                LocalDate date = month.atDay(Math.min(plan.day(), month.lengthOfMonth()));
                if (!date.isBefore(start) && !date.isAfter(last)) {
                    dates.add(date);
                }
            }
        } else {
            for (LocalDate date = start; !date.isAfter(last); date = date.plusDays(plan.every())) {
                dates.add(date);
            }
        }
        return dates;
    }
}
