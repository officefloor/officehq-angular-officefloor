package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.sheet.Plan;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Resume the plan from the sheet's today. Resuming a plan that is not paused (or one not on the sheet) is refused. */
public class ResumePlan {

    public void resume(@PathVariable("planId") String planId, @Val Sheet sheet, Out<Plan> planOut)
            throws InvalidPlanException {
        Plan plan = FindPlan.find(sheet, planId);
        if (!plan.resume(sheet.getToday())) {
            throw new InvalidPlanException("The plan is not paused.");
        }
        planOut.set(plan);
    }
}
