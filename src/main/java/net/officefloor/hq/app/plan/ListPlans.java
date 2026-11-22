package net.officefloor.hq.app.plan;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The sheet's plans, in the order added. */
public class ListPlans {
    public void list(@PathVariable("sheetId") String sheetId, PlanRepository plans, ObjectResponse<List<PlanResponse>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        response.send(plans.list(id).stream().map(PlanResponse::from).toList());
    }
}
