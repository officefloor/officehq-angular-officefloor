package net.officefloor.hq.app.plan;

import jakarta.validation.Valid;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** An archived sheet is refused only once there is a claim to make; a viewer makes none: see GeneratePlanClaims. */
public class ValidatePlanGenerate {
    public void validate(@RequestBody @Valid PlanGenerateRequest request, Out<PlanGenerateRequest> body) {
        body.set(new PlanGenerateRequest(request.user().trim()));
    }
}
