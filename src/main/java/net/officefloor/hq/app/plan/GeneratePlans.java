package net.officefloor.hq.app.plan;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimForm;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRequest;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.claim.InvalidClaimException;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/plans/generate: for every plan on the sheet, in the order they were
 *  added, add a DRAFT claim with the plan's amount for every plan date (the start, then every N days;
 *  or the plan's day in every month from the start's month, on or after the start)
 *  up to the end and the sheet's today that it has not made one for yet, dated that day with an
 *  empty note, by the claim form's rules: a date the form refuses is skipped (and tried again next
 *  time); a date a pause skips (on or after the day the plan was paused and before the day it was
 *  resumed) is never made. A plan naming a descendant sheet makes its claims on that sheet, for its
 *  person of the same name (none when there is no such person), by that sheet's claim form and
 *  written in that sheet's audit. Returns how many were made, the claims made and the sheet's plans. */
public class GeneratePlans {
    public void generate(@PathVariable("sheetId") String sheetId, @RequestBody GenerateRequest request,
            SheetStore sheets, SettingsStore settings, ClaimStore claims, PlanStore store, Audit audit,
            Rollup rollup, PeriodStore periods, PersonStore people, ObjectResponse<PlansGenerated> response)
            throws InvalidPlanException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPlanException("Sign in first.");
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidPlanException("Load the sheet first.");
        // Nothing due to make is no change: it reports 0 for anyone, a viewer included.
        boolean due = false;
        for (Plan plan : store.list(sheet)) {
            if (target(sheet, plan, claims, store) == null) continue;
            LocalDate end = LocalDate.parse(plan.end());
            List<Plan.Pause> pauses = store.pauses(plan.id());
            for (LocalDate d : dates(plan, end.isBefore(today) ? end : today)) {
                if (!Plan.skipped(pauses, d) && !store.made(plan.id(), d)) { due = true; break; }
            }
            if (due) break;
        }
        // A viewer's claim form refuses every date, so each is skipped: nothing is made, reported as 0.
        if (!due || settings.viewer(sheet, user)) {
            response.send(new PlansGenerated(0, List.of(), store.list(sheet)));
            return;
        }
        if (settings.archived(sheet)) throw new InvalidPlanException(Role.ARCHIVED_REFUSED);

        List<Claim> made = new ArrayList<>();
        for (Plan plan : store.list(sheet)) {
            Target to = target(sheet, plan, claims, store);
            if (to == null) continue;
            LocalDate end = LocalDate.parse(plan.end());
            LocalDate last = end.isBefore(today) ? end : today;
            List<Plan.Pause> pauses = store.pauses(plan.id());
            for (LocalDate d : dates(plan, last)) {
                if (Plan.skipped(pauses, d) || store.made(plan.id(), d)) continue;
                try {
                    Claim c = ClaimForm.add(to.sheet(), String.valueOf(to.personId()),
                            new ClaimRequest(plan.amount(), d.toString(), "", user, "", "", null), sheets, claims,
                            audit, rollup, periods, people, settings);
                    store.recordMade(plan.id(), d, c.id());
                    made.add(c);
                } catch (InvalidClaimException refused) {
                    // the claim form refuses this date: skipped, and tried again next time
                }
            }
        }
        response.send(new PlansGenerated(made.size(), made, store.list(sheet)));
    }

    /** Where a plan makes its claims: a sheet and a person on it. */
    private record Target(String sheet, long personId) {
    }

    /** The plan's own sheet and person; or, for a plan naming a descendant sheet, that sheet and its
     *  person of the same name (null when it has none). */
    private static Target target(String sheet, Plan plan, ClaimStore claims, PlanStore store) {
        if (plan.targetSheet() == null || plan.targetSheet().isEmpty()) return new Target(sheet, plan.personId());
        Long id = store.personNamed(plan.targetSheet(), claims.personName(sheet, plan.personId()));
        return id == null ? null : new Target(plan.targetSheet(), id);
    }

    /** The plan's dates from its start up to last, in order: every N days from the start, or its day in
     *  every month from the start's month (on the month's last day when the month is shorter), dates
     *  before the start left out. */
    static List<LocalDate> dates(Plan plan, LocalDate last) {
        List<LocalDate> out = new ArrayList<>();
        LocalDate start = LocalDate.parse(plan.start());
        if (plan.day() != null) {
            for (YearMonth m = YearMonth.from(start); !m.atDay(1).isAfter(last); m = m.plusMonths(1)) {
                LocalDate d = m.atDay(Math.min(plan.day(), m.lengthOfMonth()));
                if (!d.isBefore(start) && !d.isAfter(last)) out.add(d);
            }
        } else {
            for (LocalDate d = start; !d.isAfter(last); d = d.plusDays(plan.every())) out.add(d);
        }
        return out;
    }
}
