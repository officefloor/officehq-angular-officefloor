package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Sends the result of a bulk grade. */
public class RespondWithBulkGrade {
    public void respond(@Val BulkGradeResult result, ObjectResponse<BulkGradeResult> response) {
        response.send(result);
    }
}
