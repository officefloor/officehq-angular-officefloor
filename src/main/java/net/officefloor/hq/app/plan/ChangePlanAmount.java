package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import net.officefloor.hq.app.sheet.Plan;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Change the plan's amount from the sheet's today: claims generated from then on take the new amount. */
public class ChangePlanAmount {

    public void change(@PathVariable("planId") String planId, @Val BigDecimal amount, @Val Sheet sheet,
            Out<Plan> planOut) throws InvalidPlanException {
        Plan plan = FindPlan.find(sheet, planId);
        plan.changeAmount(sheet.getToday(), amount);
        planOut.set(plan);
    }
}
