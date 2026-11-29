package net.officefloor.hq.app.plan;

import java.util.List;
import net.officefloor.hq.app.AsOfDate;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Responds with the plans on the sheet in the order they were added (as they stood on the as-of date, when given). */
public class ListPlans {
    public void list(@PathVariable("sheetId") String sheetId, @RequestParam(value = "asOf", required = false) String asOf,
            PlanRepository repository, ObjectResponse<List<PlanResponse>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        var date = AsOfDate.parse(asOf);
        var plans = date == null ? repository.list(id) : repository.listAsOf(id, date);
        var today = plans.isEmpty() ? null : date != null ? date : repository.today(id);
        response.send(plans.stream().map(p -> PlanResponse.from(p, today)).toList());
    }
}
