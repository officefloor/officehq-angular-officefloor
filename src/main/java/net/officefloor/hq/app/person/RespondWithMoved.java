package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with the moved person's new place in the list. */
public class RespondWithMoved {
    public void respond(@Val PersonMoved moved, ObjectResponse<PersonMoved> response) {
        response.send(moved);
    }
}
