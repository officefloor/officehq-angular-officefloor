package net.officefloor.hq.app.statement;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithTreeExport {
    public void respond(@Val TreeExportResponse result, ObjectResponse<TreeExportResponse> response) {
        response.send(result);
    }
}
