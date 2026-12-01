package net.officefloor.hq.app.columns;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithUserColumns {
    public void respond(@Val UserColumnsResponse columns, ObjectResponse<UserColumnsResponse> response) {
        response.send(columns);
    }
}
