package net.officefloor.hq.app.plan;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Responds 201 with the plan just added. */
public class RespondWithPlanCreated {
    public void respond(@Parameter Plan plan, ObjectResponse<ResponseEntity<PlanResponse>> response) {
        response.send(new ResponseEntity<>(PlanResponse.from(plan), HttpStatus.CREATED));
    }
}
