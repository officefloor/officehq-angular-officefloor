package net.officefloor.hq.app.plan;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.DraftAmounts;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Change a plan's amount as of the sheet's today: the claims generated from then on take the new amount, those already
 * generated keep theirs, except those still DRAFT: each takes the new amount as the claim form would edit it (audited as
 * CLAIM_EDITED; one the claim form would refuse keeps its amount). The change is listed on the plan. Audited as
 * PLAN_CHANGED.
 */
public class ChangePlanAmount {
    public void change(@PathVariable("sheetId") String sheetId, @PathVariable("planId") String planId,
            @Val ValidPlanAmount request, SheetRepository sheets, PersonRepository people, PlanRepository plans,
            ClaimRepository claims, PeriodRepository periods, Rollup rollup, Audit audit, Out<PlanResponse> plan) throws SheetNotFoundException, InvalidPlanException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long pid;
        try {
            pid = Long.parseLong(planId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPlanException("No such plan.");
        }
        PlanResponse found = plans.find(id, pid).orElseThrow(() -> new InvalidPlanException("No such plan."));
        plans.changeAmount(id, pid, request.amount(), today);
        PlanResponse changed = plans.find(id, pid).orElseThrow();
        String name = people.name(id, found.personId()).orElse("");
        audit.change("PLAN_CHANGED", id, request.user(), "name=" + name, "start=" + found.start(),
                "amount=" + changed.amount());
        // the drafts it made take the new amount, on the sheet they were made on
        String on = found.sheet() == null ? id : found.sheet();
        for (long cid : plans.claimsMade(pid)) {
            DraftAmounts.edit(on, cid, request.amount(), request.user(), claims, people, periods, audit, rollup);
        }
        plan.set(plans.find(id, pid).orElse(changed));
    }
}
