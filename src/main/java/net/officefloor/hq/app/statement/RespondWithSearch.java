package net.officefloor.hq.app.statement;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithSearch {
    public void respond(@Val SearchResponse result, ObjectResponse<SearchResponse> response) {
        response.send(result);
    }
}
