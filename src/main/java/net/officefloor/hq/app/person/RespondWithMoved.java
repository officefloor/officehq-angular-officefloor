package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithMoved {
    public void respond(@Val MovedResponse moved, ObjectResponse<MovedResponse> response) {
        response.send(moved);
    }
}
