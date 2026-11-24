package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.sheet.Plan;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Pause the plan from the sheet's today. Pausing a plan already paused (or one not on the sheet) is refused. */
public class PausePlan {

    public void pause(@PathVariable("planId") String planId, @Val Sheet sheet, Out<Plan> planOut)
            throws InvalidPlanException {
        Plan plan = FindPlan.find(sheet, planId);
        if (!plan.pause(sheet.getToday())) {
            throw new InvalidPlanException("The plan is already paused.");
        }
        planOut.set(plan);
    }
}
