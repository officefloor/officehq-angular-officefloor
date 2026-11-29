package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with the statement taken: the person and their claims as they are now. */
public class RespondWithStatement {
    public void respond(@Val Statement statement, ObjectResponse<Statement> response) {
        response.send(statement);
    }
}
