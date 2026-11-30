package net.officefloor.hq.app.claim;

import jakarta.validation.Valid;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateClaimResettle {
    public void validate(@RequestBody @Valid ClaimResettleRequest request, Out<ClaimResettle> body) {
        body.set(new ClaimResettle(request.user().trim()));
    }
}
