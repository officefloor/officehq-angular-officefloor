package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.claim.PlanClaims;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithPlansGenerated {
    public void respond(@Val PlanGenerate change, @Val PlanClaims made, PlanRepository plans,
            ObjectResponse<PlansGeneratedResponse> response) {
        response.send(new PlansGeneratedResponse(made.claims().size(),
                made.claims().stream().map(ClaimResponse::from).toList(),
                plans.list(change.sheetId()).stream().map(PlanResponse::from).toList()));
    }
}
