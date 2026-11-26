package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Sends the lines found by a tree search. */
public class RespondWithTreeSearch {
    public void respond(@Val TreeSearch search, ObjectResponse<TreeSearch> response) {
        response.send(search);
    }
}
