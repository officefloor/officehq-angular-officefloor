package net.officefloor.hq.app.plan;

import java.util.List;
import net.officefloor.hq.app.history.AsOf;
import net.officefloor.hq.app.history.ChangeHistory;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** The sheet's plans in the order added (as they stood at the end of the as-of date, when given). */
public class ListPlans {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "asof", required = false) String asof, ChangeHistory history, PlanRepository plans,
            ObjectResponse<List<PlanResponse>> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        response.send(AsOf.read(history, id, asof, () -> plans.list(id), jdbc -> new PlanRepository(jdbc).list(id)));
    }
}
