package net.officefloor.hq.app.plan;

import java.util.List;
import java.time.LocalDate;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The sheet's plans, in the order added. */
public class ListPlans {
    public void list(@PathVariable("sheetId") String sheetId, PlanRepository plans, SheetRepository sheets, ObjectResponse<List<PlanResponse>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        LocalDate today = sheets.find(id).map(Sheet::today).orElse(null);
        response.send(plans.list(id).stream().map(p -> PlanResponse.from(p, today)).toList());
    }
}
