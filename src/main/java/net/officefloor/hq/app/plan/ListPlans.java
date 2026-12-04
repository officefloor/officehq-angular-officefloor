package net.officefloor.hq.app.plan;

import java.util.List;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** GET /api/sheets/{sheetId}/plans: the sheet's plans, in the order they were added. */
public class ListPlans {
    public void list(@PathVariable("sheetId") String sheetId, PlanStore store, ObjectResponse<List<Plan>> response)
            throws InvalidSheetRequestException {
        response.send(store.list(SheetIds.check(sheetId)));
    }
}
