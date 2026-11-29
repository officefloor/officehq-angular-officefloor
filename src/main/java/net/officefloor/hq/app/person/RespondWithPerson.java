package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with the edited person. */
public class RespondWithPerson {
    public void respond(@Val PersonResponse person, ObjectResponse<PersonResponse> response) {
        response.send(person);
    }
}
