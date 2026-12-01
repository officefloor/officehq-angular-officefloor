package net.officefloor.hq.app.plan;

import jakarta.validation.Valid;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidatePlanPause {
    public void validate(@RequestBody @Valid PlanPauseRequest request, Out<PlanPauseRequest> body) {
        body.set(new PlanPauseRequest(request.user().trim()));
    }
}
