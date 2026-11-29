package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with the person's patrons after naming one. */
public class RespondWithPatrons {
    public void respond(@Val PatronsResponse patrons, ObjectResponse<PatronsResponse> response) {
        response.send(patrons);
    }
}
