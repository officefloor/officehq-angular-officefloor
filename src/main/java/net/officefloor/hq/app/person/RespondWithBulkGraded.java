package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with how many people were graded, and those people. */
public class RespondWithBulkGraded {
    public void respond(@Val BulkGraded result, ObjectResponse<BulkGraded> response) {
        response.send(result);
    }
}
