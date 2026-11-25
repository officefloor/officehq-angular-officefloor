package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a status change: the status to move to is OPEN, SETTLED or VOID. */
public class ValidateClaimStatus {
    public void validate(@RequestBody ClaimStatusRequest request, Out<ClaimStatus> status)
            throws InvalidClaimStatusException {
        String s = request == null || request.status() == null ? "" : request.status().trim();
        ClaimStatus target;
        try {
            target = ClaimStatus.valueOf(s);
        } catch (IllegalArgumentException e) {
            target = null;
        }
        if (target == null || target == ClaimStatus.DRAFT) {
            throw new InvalidClaimStatusException("A claim can only be opened, settled or voided", false);
        }
        status.set(target);
    }
}
