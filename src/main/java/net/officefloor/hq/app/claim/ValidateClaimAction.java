package net.officefloor.hq.app.claim;

import java.util.Locale;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the status action and check it names a known change before anything is loaded. */
public class ValidateClaimAction {

    public void validate(@RequestBody ClaimStatusRequest request, Out<ClaimAction> actionOut)
            throws InvalidClaimException {
        String action = request == null || request.action() == null ? "" : request.action().trim();
        try {
            actionOut.set(ClaimAction.valueOf(action.toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            throw new InvalidClaimException("Choose open, settle or void.");
        }
    }
}
