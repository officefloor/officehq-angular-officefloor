package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Sends the people of a whole tree for the tree export. */
public class RespondWithTreePeople {
    public void respond(@Val TreePeople people, ObjectResponse<TreePeople> response) {
        response.send(people);
    }
}
