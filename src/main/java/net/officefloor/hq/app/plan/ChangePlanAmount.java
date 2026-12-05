package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/**
 * Changes the plan's amount from the sheet's today: claims generated from then on take the new amount, those already
 * generated keep theirs. The plan as now stored goes on.
 */
public class ChangePlanAmount {
    public Plan change(@Val Plan plan, @Val PlanAmount amount, @Val Sheet sheet, PlanRepository repository) {
        repository.changeAmount(plan.id(), sheet.todayDate(), amount.cents());
        return repository.find(plan.id());
    }
}
