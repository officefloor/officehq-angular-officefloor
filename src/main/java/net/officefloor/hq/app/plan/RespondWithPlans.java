package net.officefloor.hq.app.plan;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

public class RespondWithPlans {
    public void respond(@PathVariable("sheetId") String sheetId, PlanRepository plans,
            @org.springframework.web.bind.annotation.RequestParam(name = net.officefloor.hq.app.asof.AsOfView.PREVIEW, required = false) String preview,
            net.officefloor.hq.app.asof.AsOfView view,
            ObjectResponse<List<PlanResponse>> response) {
        String id = sheetId.trim();
        response.send(view.read(id, (String) null, preview, () -> plans.list(id)));
    }
}
