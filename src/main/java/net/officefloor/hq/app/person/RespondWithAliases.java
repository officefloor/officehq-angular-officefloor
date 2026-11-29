package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with the person's aliases after adding one. */
public class RespondWithAliases {
    public void respond(@Val AliasesResponse aliases, ObjectResponse<AliasesResponse> response) {
        response.send(aliases);
    }
}
