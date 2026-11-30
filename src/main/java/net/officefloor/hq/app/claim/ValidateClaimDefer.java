package net.officefloor.hq.app.claim;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateClaimDefer {
    public void validate(@RequestBody @Valid ClaimDeferRequest request, Out<ClaimDefer> body)
            throws InvalidClaimException {
        String until = request.until() == null ? "" : request.until().trim();
        if (until.isEmpty()) {
            throw new InvalidClaimException("Pick the date to defer the claim until.");
        }
        try {
            body.set(new ClaimDefer(request.user().trim(), LocalDate.parse(until)));
        } catch (DateTimeParseException e) {
            throw new InvalidClaimException("The date to defer until must be yyyy-mm-dd.");
        }
    }
}
