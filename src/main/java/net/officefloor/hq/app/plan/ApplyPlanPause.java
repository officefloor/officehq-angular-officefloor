package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/** Pause a running plan from the sheet's today, or resume a paused one from the sheet's today. */
public class ApplyPlanPause {
    public void apply(@Val PlanPauseChange change, PlanRepository plans, PersonRepository people, SheetRepository sheets,
            Audit audit) throws InvalidPlanException {
        Plan plan = plans.find(change.sheetId(), change.planId())
                .orElseThrow(() -> new InvalidPlanException("No such plan"));
        if (change.pause() == plan.paused()) {
            throw new InvalidPlanException(plan.paused() ? "The plan is already paused" : "The plan is not paused");
        }
        var today = sheets.find(change.sheetId()).orElseThrow().today();
        if (change.pause()) {
            plans.pause(plan.id(), today);
        } else {
            plans.resume(plan.id(), today);
        }
        String name = people.find(change.sheetId(), plan.personId()).map(Person::name).orElse("");
        audit.record((change.pause() ? "PLAN_PAUSED" : "PLAN_RESUMED") + " sheet=" + change.sheetId() + " by="
                + change.user() + " name=" + name + " start=" + plan.start());
    }
}
