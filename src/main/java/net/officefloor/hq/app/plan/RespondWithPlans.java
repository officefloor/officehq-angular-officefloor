package net.officefloor.hq.app.plan;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the sheet's plans, in the order they were added (none for a sheet never used). */
public class RespondWithPlans {
    public void respond(@PathVariable("sheetId") String sheetId, PlanRepository repository,
            ObjectResponse<List<PlanResponse>> response) {
        response.send(repository.list(sheetId.trim()).stream().map(PlanResponse::from).toList());
    }
}
