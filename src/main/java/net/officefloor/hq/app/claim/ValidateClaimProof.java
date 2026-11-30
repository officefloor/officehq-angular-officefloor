package net.officefloor.hq.app.claim;

import jakarta.validation.Valid;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateClaimProof {
    public void validate(@RequestBody @Valid ClaimProofRequest request, Out<ClaimProof> body) {
        body.set(new ClaimProof(request.user().trim()));
    }
}
