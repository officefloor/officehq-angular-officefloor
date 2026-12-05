package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Resumes the paused plan on the sheet's today; refuses a plan that is running. The plan as now stored goes on. */
public class ResumePlan {
    public Plan resume(@Val Plan plan, @Val Sheet sheet, PlanRepository repository) throws InvalidPlanException {
        if (!plan.paused()) {
            throw new InvalidPlanException("The plan is not paused.");
        }
        repository.resume(plan.id(), sheet.todayDate());
        return repository.find(plan.id());
    }
}
