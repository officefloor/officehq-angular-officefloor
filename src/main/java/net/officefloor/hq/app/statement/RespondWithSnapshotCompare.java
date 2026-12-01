package net.officefloor.hq.app.statement;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithSnapshotCompare {
    public void respond(@Val SnapshotCompareResponse result, ObjectResponse<SnapshotCompareResponse> response) {
        response.send(result);
    }
}
