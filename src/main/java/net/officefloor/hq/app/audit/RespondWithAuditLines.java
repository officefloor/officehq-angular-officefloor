package net.officefloor.hq.app.audit;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithAuditLines {
    public void respond(@Val AuditLinesResponse lines, ObjectResponse<AuditLinesResponse> response) {
        response.send(lines);
    }
}
