package net.officefloor.hq.app.plan;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with the plan as it stands now. */
public class RespondWithPlan {
    public void respond(@Val Plan plan, PlanRepository plans, ObjectResponse<PlanResponse> response) {
        response.send(PlanResponse.from(plan, plans.today(plan.sheetId())));
    }
}
