package net.officefloor.hq.app.grade;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;

/** Responds with how many people a grade merge changed. */
public class RespondWithGradeMerge {
    public void respond(@Parameter GradeMergeResponse result, ObjectResponse<GradeMergeResponse> response) {
        response.send(result);
    }
}
