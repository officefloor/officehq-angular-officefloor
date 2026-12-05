package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with the plan as now stored. */
public class RespondWithPlan {
    public void respond(@Parameter Plan plan, @Val Sheet sheet, ObjectResponse<PlanResponse> response) {
        response.send(PlanResponse.from(plan, sheet.todayDate()));
    }
}
