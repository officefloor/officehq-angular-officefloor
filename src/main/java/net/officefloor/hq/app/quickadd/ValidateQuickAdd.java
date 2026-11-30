package net.officefloor.hq.app.quickadd;

import jakarta.validation.Valid;
import net.officefloor.hq.app.claim.InvalidClaimException;
import net.officefloor.hq.app.claim.ClaimAmount;
import net.officefloor.hq.app.person.InvalidPersonException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateQuickAdd {
    public void validate(@RequestBody @Valid QuickAddRequest request, Out<ValidQuickAdd> body)
            throws InvalidPersonException, InvalidClaimException {
        if (request.name() == null || request.name().trim().isEmpty()) {
            throw new InvalidPersonException("A person needs a name.");
        }
        body.set(new ValidQuickAdd(request.user().trim(), request.name().trim(), ClaimAmount.parse(request.amount())));
    }
}
