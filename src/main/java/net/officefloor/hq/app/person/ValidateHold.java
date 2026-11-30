package net.officefloor.hq.app.person;

import jakarta.validation.Valid;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateHold {
    public void validate(@RequestBody @Valid HoldRequest request, Out<HoldRequest> body) {
        body.set(new HoldRequest(request.user().trim()));
    }
}
