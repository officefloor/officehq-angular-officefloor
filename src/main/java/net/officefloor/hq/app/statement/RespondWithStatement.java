package net.officefloor.hq.app.statement;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithStatement {
    public void respond(@Val StatementResponse statement, ObjectResponse<StatementResponse> response) {
        response.send(statement);
    }
}
