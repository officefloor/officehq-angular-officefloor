package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with the sheet after a grade merge and how many people were given the other grade. */
public class RespondWithGradeMerge {
    public void respond(@Val GradeMergeResult result, ObjectResponse<GradeMergeResult> response) {
        response.send(result);
    }
}
