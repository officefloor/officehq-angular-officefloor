package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithPatron {
    public void respond(@Val PatronResponse patron, ObjectResponse<PatronResponse> response) {
        response.send(patron);
    }
}
