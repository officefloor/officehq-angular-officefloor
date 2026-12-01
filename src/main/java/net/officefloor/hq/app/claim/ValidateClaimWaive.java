package net.officefloor.hq.app.claim;

import jakarta.validation.Valid;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateClaimWaive {
    public void validate(@RequestBody @Valid ClaimWaiveRequest request, Out<ClaimWaive> body) {
        body.set(new ClaimWaive(request.user().trim()));
    }
}
