package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.claim.PlanClaims;
import net.officefloor.plugin.variable.Val;
import java.time.LocalDate;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;

public class RespondWithPlansGenerated {
    public void respond(@Val PlanGenerate change, @Val PlanClaims made, PlanRepository plans, SheetRepository sheets,
            ObjectResponse<PlansGeneratedResponse> response) {
        LocalDate today = sheets.find(change.sheetId()).map(Sheet::today).orElse(null);
        response.send(new PlansGeneratedResponse(made.claims().size(),
                made.claims().stream().filter(c -> c.sheetId().equals(change.sheetId())).map(ClaimResponse::from).toList(),
                plans.list(change.sheetId()).stream().map(p -> PlanResponse.from(p, today)).toList()));
    }
}
