package net.officefloor.hq.app.plan;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Changes the checked plan's amount from the sheet's today on: claims generated from then on take it. */
public class ApplyPlanAmount {
    public void apply(@Val ValidPlanAmount request, PlanRepository repository, Out<Plan> plan) {
        repository.changeAmount(request.sheetId(), request.plan().id(), request.amount(), request.user());
        plan.set(repository.find(request.sheetId(), request.plan().id()));
    }
}
