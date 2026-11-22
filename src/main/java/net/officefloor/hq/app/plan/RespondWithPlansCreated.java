package net.officefloor.hq.app.plan;

import java.util.List;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** The sheet's plans as they now stand, after one was added. */
public class RespondWithPlansCreated {
    public void respond(@Val PlanChange change, PlanRepository plans, ObjectResponse<ResponseEntity<List<PlanResponse>>> response) {
        response.send(new ResponseEntity<>(plans.list(change.sheetId()).stream().map(PlanResponse::from).toList(),
                HttpStatus.CREATED));
    }
}
