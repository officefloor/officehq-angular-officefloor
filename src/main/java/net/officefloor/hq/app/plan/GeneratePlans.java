package net.officefloor.hq.app.plan;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimFields;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.settings.RefuseViewer;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/plans/generate: for every plan on the sheet, in the order added, a DRAFT claim
 * of the plan's amount (empty note) for each plan date (the start, then every N days; or the plan's day in each month) up to its end and the
 * sheet's today that the plan has not made one for yet. Each is added by the claim form's rules: a date they
 * refuse is skipped (and tried again next time). A press that has nothing to make changes nothing, so it
 * answers 0 for anyone; for a viewer or on an archived sheet the claim form refuses every date, so the press
 * makes nothing, writes nothing and answers 0. A plan date skipped by a pause of the plan is never made.
 */
public class GeneratePlans {
    public void generate(@PathVariable("sheetId") String sheetId, PlanStore plans, ClaimStore claims,
            PeriodStore periods, PersonStore people, SettingsStore settings,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<GenerateResult> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        LocalDate today = claims.today(sheet);
        List<Claim> made = new ArrayList<>();
        int count = 0;
        if (anyDue(plans, sheet, today)) {
            try {
                new RefuseViewer().refuse(sheetId, user, settings);
            } catch (InvalidSheetRequestException e) {
                // the claim form refuses every date for this user: each is skipped (tried again next time)
                response.send(new GenerateResult(0, made, plans.list(sheet)));
                return;
            }
        }
        for (Plan plan : plans.list(sheet)) {
            // a plan naming a descendant sheet makes its claims there, for the person of the same name, by that
            // sheet's rules and in that sheet's audit; none when there is no such person (or that sheet refuses)
            String on = plan.sheet() != null ? plan.sheet() : sheet;
            long personId = plan.personId();
            if (plan.sheet() != null) {
                net.officefloor.hq.app.person.Person there = people.findByName(on,
                        claims.personName(sheet, plan.personId()));
                if (there == null) {
                    continue;
                }
                try {
                    new RefuseViewer().refuse(on, user, settings);
                } catch (InvalidSheetRequestException e) {
                    continue;
                }
                personId = there.id();
            }
            Set<LocalDate> done = plans.madeDates(plan.id());
            LocalDate end = LocalDate.parse(plan.end());
            LocalDate last = end.isBefore(today) ? end : today;
            for (LocalDate d : plan.datesUpTo(last)) {
                if (done.contains(d)) {
                    continue;
                }
                ClaimFields fields = new ClaimFields(new java.math.BigDecimal(plan.amount()), d, "");
                Claim claim;
                Rollup.Snapshot before = rollup.snapshot(on);
                try {
                    periods.refuseIfClosed(on, claims.dueByFor(on, personId, d));
                    people.refuseIfRetiredBefore(on, personId, d);
                    claim = claims.add(on, personId, fields, by);
                } catch (InvalidSheetRequestException e) {
                    continue; // refused by the claim form's rules: tried again next time
                }
                plans.recordMade(plan.id(), d, claim.id());
                String name = claims.personName(on, personId);
                audit.record("CLAIM_ADDED sheet=" + on + " by=" + by + " person=" + name + " amount="
                        + claim.amount() + " date=" + claim.date());
                if (claim.lateEntry()) {
                    audit.record("LATE_ENTRY sheet=" + on + " by=" + by + " person=" + name + " amount="
                            + claim.amount() + " date=" + claim.date());
                }
                rollup.report(on, by, before);
                count++;
                if (on.equals(sheet)) {
                    made.add(claim); // a claim made on a descendant sheet is not one of this sheet's
                }
            }
        }
        response.send(new GenerateResult(count, made, plans.list(sheet)));
    }

    /** Whether any plan on the sheet has a date up to its end and today it has not made a claim for. */
    private static boolean anyDue(PlanStore plans, String sheet, LocalDate today) {
        for (Plan plan : plans.list(sheet)) {
            Set<LocalDate> done = plans.madeDates(plan.id());
            LocalDate end = LocalDate.parse(plan.end());
            for (LocalDate d : plan.datesUpTo(end.isBefore(today) ? end : today)) {
                if (!done.contains(d)) {
                    return true;
                }
            }
        }
        return false;
    }
}
