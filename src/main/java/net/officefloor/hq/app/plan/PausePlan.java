package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Pauses the plan from the sheet's today; refuses a plan already paused. The plan as now stored goes on. */
public class PausePlan {
    public Plan pause(@Val Plan plan, @Val Sheet sheet, PlanRepository repository) throws InvalidPlanException {
        if (plan.paused()) {
            throw new InvalidPlanException("The plan is already paused.");
        }
        repository.pause(plan.id(), sheet.todayDate());
        return repository.find(plan.id());
    }
}
