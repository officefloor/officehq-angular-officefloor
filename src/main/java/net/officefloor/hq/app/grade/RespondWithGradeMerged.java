package net.officefloor.hq.app.grade;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with how many people were given the other grade, and those people. */
public class RespondWithGradeMerged {
    public void respond(@Val GradeMerged result, ObjectResponse<GradeMerged> response) {
        response.send(result);
    }
}
