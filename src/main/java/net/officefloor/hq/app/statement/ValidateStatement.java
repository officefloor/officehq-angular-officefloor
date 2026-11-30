package net.officefloor.hq.app.statement;

import jakarta.validation.Valid;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateStatement {
    public void validate(@RequestBody @Valid StatementRequest request, Out<StatementRequest> body) {
        body.set(new StatementRequest(request.user().trim()));
    }
}
