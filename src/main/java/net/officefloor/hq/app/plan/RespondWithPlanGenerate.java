package net.officefloor.hq.app.plan;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;

/** Responds with how many claims the generate made. */
public class RespondWithPlanGenerate {
    public void respond(@Parameter PlanGenerateResponse result, ObjectResponse<PlanGenerateResponse> response) {
        response.send(result);
    }
}
