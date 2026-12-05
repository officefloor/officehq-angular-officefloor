package net.officefloor.hq.app.plan;

import java.util.List;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Responds with the sheet's plans, in the order they were added (none for a sheet never used), each with its next
 * dates after the sheet's today.
 */
public class RespondWithPlans {
    public void respond(@PathVariable("sheetId") String sheetId, PlanRepository repository, SheetRepository sheets,
            ObjectResponse<List<PlanResponse>> response) {
        String id = sheetId.trim();
        List<Plan> plans = repository.list(id);
        if (plans.isEmpty() || !sheets.exists(id)) {
            response.send(List.of());
            return;
        }
        java.time.LocalDate today = sheets.today(id);
        response.send(plans.stream().map(p -> PlanResponse.from(p, today)).toList());
    }
}
