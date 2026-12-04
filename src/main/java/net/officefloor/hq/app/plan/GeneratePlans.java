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
            Set<LocalDate> done = plans.madeDates(plan.id());
            LocalDate end = LocalDate.parse(plan.end());
            LocalDate last = end.isBefore(today) ? end : today;
            for (LocalDate d : plan.datesUpTo(last)) {
                if (done.contains(d)) {
                    continue;
                }
                ClaimFields fields = new ClaimFields(new java.math.BigDecimal(plan.amount()), d, "");
                Claim claim;
                Rollup.Snapshot before = rollup.snapshot(sheet);
                try {
                    periods.refuseIfClosed(sheet, claims.dueByFor(sheet, plan.personId(), d));
                    people.refuseIfRetiredBefore(sheet, plan.personId(), d);
                    claim = claims.add(sheet, plan.personId(), fields, by);
                } catch (InvalidSheetRequestException e) {
                    continue; // refused by the claim form's rules: tried again next time
                }
                plans.recordMade(plan.id(), d, claim.id());
                String name = claims.personName(sheet, plan.personId());
                audit.record("CLAIM_ADDED sheet=" + sheet + " by=" + by + " person=" + name + " amount="
                        + claim.amount() + " date=" + claim.date());
                if (claim.lateEntry()) {
                    audit.record("LATE_ENTRY sheet=" + sheet + " by=" + by + " person=" + name + " amount="
                            + claim.amount() + " date=" + claim.date());
                }
                rollup.report(sheet, by, before);
                made.add(claim);
            }
        }
        response.send(new GenerateResult(made.size(), made, plans.list(sheet)));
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
