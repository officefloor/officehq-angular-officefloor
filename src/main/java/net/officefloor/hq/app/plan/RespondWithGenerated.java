package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with how many claims were made, the claims made on this sheet, and the plans with their counts. */
public class RespondWithGenerated {
    public void respond(@Val ValidGenerate request, @Val GeneratedClaims generated, PlanRepository plans,
            ClaimRepository claims, ObjectResponse<GenerateResponse> response) {
        var made = generated.claims().stream().filter(m -> m.claim().sheetId().equals(request.sheetId())).map(m -> ClaimResponse.from(m.claim(), claims)).toList();
        var today = plans.today(request.sheetId());
        response.send(new GenerateResponse(generated.claims().size(), made,
                plans.list(request.sheetId()).stream().map(p -> PlanResponse.from(p, today)).toList()));
    }
}
