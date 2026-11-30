package net.officefloor.hq.app.plan;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Pauses or resumes the checked plan on the sheet's today. */
public class ApplyPlanPause {
    public void apply(@Val ValidPlanPause request, PlanRepository repository, Out<Plan> plan) {
        if (request.paused()) {
            repository.pause(request.sheetId(), request.plan().id(), request.user());
        } else {
            repository.resume(request.sheetId(), request.plan().id(), request.user());
        }
        plan.set(repository.find(request.sheetId(), request.plan().id()));
    }
}
