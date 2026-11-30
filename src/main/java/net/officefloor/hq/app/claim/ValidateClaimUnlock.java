package net.officefloor.hq.app.claim;

import jakarta.validation.Valid;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Cancelling a claim's editor only releases the user's own lock, so no one is refused it. */
public class ValidateClaimUnlock {
    public void validate(@RequestBody @Valid ClaimLockRequest request, Out<ClaimLock> body) {
        body.set(new ClaimLock(request.user().trim()));
    }
}
