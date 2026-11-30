package net.officefloor.hq.app.period;

import jakarta.validation.Valid;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidatePeriodClose {
    public void validate(@RequestBody @Valid PeriodCloseRequest request, Out<PeriodCloseRequest> body) {
        body.set(request);
    }
}
